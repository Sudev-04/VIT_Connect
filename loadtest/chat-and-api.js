// k6 load test for VIT-Connect: concurrent WebSocket chat users plus REST API traffic.
//
//   k6 run -e BASE_URL=http://localhost:8080 -e USERS=200 -e HOLD_SECONDS=60 loadtest/chat-and-api.js
//
// What it does
//   setup():  signs up USERS students, pairs them up (2k <-> 2k+1), connects each pair and opens
//             their 1:1 chat, and creates 300 posts (some team requests) for the feed.
//   chat:     every student opens ONE WebSocket (STOMP, like the app), subscribes to their messages,
//             and sends a message to their partner every ~2 s for HOLD_SECONDS. Each message carries
//             the send time, so the partner measures real delivery latency (chat_delivery_ms).
//   api:      at the same time, 50 HTTP requests/second of normal app traffic: feed, team finder,
//             people search, likes, notification badge, chat list.

import http from 'k6/http';
import { check, sleep } from 'k6';
import { WebSocket } from 'k6/websockets';
import { Counter, Rate, Trend } from 'k6/metrics';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const WS_URL = BASE.replace(/^http/, 'ws') + '/ws';
const USERS = Number(__ENV.USERS || 200); // must be even
const HOLD_SECONDS = Number(__ENV.HOLD_SECONDS || 60);
const API_RATE = Number(__ENV.API_RATE || 50);

const chatDelivery = new Trend('chat_delivery_ms', true);
const wsConnected = new Rate('ws_connect_success');
const sent = new Counter('chat_messages_sent');
const received = new Counter('chat_messages_received');

export const options = {
  setupTimeout: '300s',
  scenarios: {
    chat: {
      executor: 'per-vu-iterations', vus: USERS, iterations: 1,
      maxDuration: `${HOLD_SECONDS + 60}s`, exec: 'chatUser',
    },
    api: {
      executor: 'constant-arrival-rate', rate: API_RATE, timeUnit: '1s', duration: `${HOLD_SECONDS}s`,
      preAllocatedVUs: 50, maxVUs: 150, exec: 'apiUser', startTime: '10s',
    },
  },
  thresholds: {
    'http_req_failed{scenario:api}': ['rate<0.01'],
    'http_req_duration{scenario:api}': ['p(95)<300'],
    chat_delivery_ms: ['p(95)<500'],
    ws_connect_success: ['rate>0.99'],
  },
};

const JSON_HEADERS = { 'Content-Type': 'application/json' };
const auth = (token) => ({ headers: { ...JSON_HEADERS, Authorization: `Bearer ${token}` } });
const SKILLS = ['java', 'spring boot', 'react native', 'python', 'machine learning', 'figma', 'android', 'docker'];

// ---------- setup: create students, pairs, chats and posts ----------
export function setup() {
  const run = Date.now();
  const users = [];
  for (let start = 0; start < USERS; start += 25) {
    const batch = [];
    for (let i = start; i < Math.min(start + 25, USERS); i++) {
      batch.push(['POST', `${BASE}/api/auth/register`, JSON.stringify({
        email: `lt${run}.${i}@vitapstudent.ac.in`, password: 'password123', fullName: `Load Tester ${i}`, campus: 'AP',
      }), { headers: JSON_HEADERS, tags: { name: 'setup' } }]);
    }
    http.batch(batch).forEach((res) => {
      const body = res.json();
      users.push({ id: body.user.id, token: body.token });
    });
  }

  // Give everyone skills so people search has results.
  http.batch(users.map((u, i) => ['PUT', `${BASE}/api/users/me`, JSON.stringify({
    fullName: `Load Tester ${i}`, skills: [SKILLS[i % SKILLS.length], SKILLS[(i + 3) % SKILLS.length]],
  }), { ...auth(u.token), tags: { name: 'setup' } }]));

  const conversationOf = new Array(USERS);
  for (let k = 0; k < USERS; k += 2) {
    const a = users[k];
    const b = users[k + 1];
    const req = http.post(`${BASE}/api/connections/users/${b.id}`, null, { ...auth(a.token), tags: { name: 'setup' } }).json();
    http.post(`${BASE}/api/connections/${req.id}/accept`, null, { ...auth(b.token), tags: { name: 'setup' } });
    const chat = http.post(`${BASE}/api/conversations/direct/${b.id}`, null, { ...auth(a.token), tags: { name: 'setup' } }).json();
    conversationOf[k] = chat.id;
    conversationOf[k + 1] = chat.id;
  }

  const postIds = [];
  for (let start = 0; start < 300; start += 25) {
    const batch = [];
    for (let i = start; i < start + 25; i++) {
      const team = i % 4 === 0;
      batch.push(['POST', `${BASE}/api/posts`, JSON.stringify(team
        ? { type: 'TEAM_REQUEST', title: `Team ${i}`, content: 'Looking for teammates', teamSizeNeeded: 2, skills: [SKILLS[i % 8]] }
        : { type: 'GENERAL', content: `Load test post ${i}`, skills: [SKILLS[i % 8]] }),
        { ...auth(users[i % USERS].token), tags: { name: 'setup' } }]);
    }
    http.batch(batch).forEach((res) => postIds.push(res.json().id));
  }
  return { users, conversationOf, postIds };
}

// ---------- STOMP over WebSocket (the same protocol the app uses) ----------
const NUL = '\u0000';
function frame(command, headers, body = '') {
  return `${command}\n${Object.entries(headers).map(([k, v]) => `${k}:${v}`).join('\n')}\n\n${body}${NUL}`;
}

export function chatUser(data) {
  const index = __VU - 1;
  const me = data.users[index];
  const conversationId = data.conversationOf[index];
  sleep((index % 20) * 0.1); // stagger connections a little, like real users opening the app

  const ws = new WebSocket(WS_URL);
  let connected = false;
  let sendTimer;

  ws.onopen = () => {
    ws.send(frame('CONNECT', { 'accept-version': '1.2', 'heart-beat': '0,0', Authorization: `Bearer ${me.token}` }));
  };

  ws.onmessage = (event) => {
    const raw = typeof event.data === 'string' ? event.data : String.fromCharCode(...new Uint8Array(event.data));
    for (const f of raw.split(NUL)) {
      const text = f.replace(/^\n+/, '');
      if (!text) continue;
      const command = text.slice(0, text.indexOf('\n'));
      if (command === 'CONNECTED') {
        connected = true;
        wsConnected.add(true);
        ws.send(frame('SUBSCRIBE', { id: 'sub-0', destination: '/user/queue/messages' }));
        sendTimer = setInterval(() => {
          const content = `lt:${Date.now()}:${me.id}`;
          ws.send(frame('SEND', { destination: '/app/chat.send', 'content-type': 'application/json' },
            JSON.stringify({ conversationId, content })));
          sent.add(1);
        }, 1500 + Math.floor(Math.random() * 1000));
      } else if (command === 'MESSAGE') {
        const message = JSON.parse(text.slice(text.indexOf('\n\n') + 2));
        const [, sentAt, senderId] = message.content.split(':');
        if (Number(senderId) !== me.id) { // my partner's message: measure end-to-end delivery
          chatDelivery.add(Date.now() - Number(sentAt));
          received.add(1);
        }
      } else if (command === 'ERROR') {
        if (!connected) wsConnected.add(false);
      }
    }
  };

  ws.onerror = () => {
    if (!connected) wsConnected.add(false);
  };

  setTimeout(() => {
    clearInterval(sendTimer);
    ws.close();
  }, HOLD_SECONDS * 1000);
}

// ---------- REST traffic ----------
export function apiUser(data) {
  const me = data.users[Math.floor(Math.random() * data.users.length)];
  const r = Math.random();
  let res;
  if (r < 0.40) {
    res = http.get(`${BASE}/api/posts?limit=20`, { ...auth(me.token), tags: { name: 'GET feed' } });
  } else if (r < 0.55) {
    res = http.get(`${BASE}/api/posts?limit=20&type=TEAM_REQUEST&teamStatus=OPEN`, { ...auth(me.token), tags: { name: 'GET team finder' } });
  } else if (r < 0.75) {
    const skill = encodeURIComponent(SKILLS[Math.floor(Math.random() * SKILLS.length)]);
    res = http.get(`${BASE}/api/users?skill=${skill}&size=20`, { ...auth(me.token), tags: { name: 'GET people search' } });
  } else if (r < 0.85) {
    const postId = data.postIds[Math.floor(Math.random() * data.postIds.length)];
    res = http.post(`${BASE}/api/posts/${postId}/like`, null, { ...auth(me.token), tags: { name: 'POST like' } });
  } else if (r < 0.95) {
    res = http.get(`${BASE}/api/notifications/unread-count`, { ...auth(me.token), tags: { name: 'GET unread count' } });
  } else {
    res = http.get(`${BASE}/api/conversations`, { ...auth(me.token), tags: { name: 'GET chats' } });
  }
  check(res, { 'status is 2xx': (x) => x.status >= 200 && x.status < 300 });
}
