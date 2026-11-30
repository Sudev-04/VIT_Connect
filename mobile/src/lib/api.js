// Small wrapper around fetch for the VIT-Connect backend.
// The server address comes from EXPO_PUBLIC_API_URL: mobile/.env for local development (your laptop's
// Wi-Fi IP), or the hosting provider's build settings for the public version.

export const API_URL = (process.env.EXPO_PUBLIC_API_URL || 'http://localhost:8080').replace(/\/$/, '');
export const WS_URL = API_URL.replace(/^http/, 'ws') + '/ws';

const IS_LOCAL = /^http:\/\/(localhost|127\.|10\.|192\.168\.|172\.)/.test(API_URL);
const SLOW_AFTER_MS = 3500;

let token = null;
let onUnauthorized = () => {};

// "Is the server slow right now?" The free hosting plan puts the server to sleep when nobody uses it,
// and the first request then takes up to a minute. The app shows a "waking up" banner meanwhile.
let pending = 0;
let slowTimer = null;
let slow = false;
const slowListeners = new Set();

function setSlow(value) {
  if (slow === value) return;
  slow = value;
  slowListeners.forEach((fn) => fn(value));
}

export function onSlowChange(fn) {
  slowListeners.add(fn);
  fn(slow);
  return () => slowListeners.delete(fn);
}

function requestStarted() {
  pending += 1;
  if (!slowTimer) slowTimer = setTimeout(() => setSlow(true), SLOW_AFTER_MS);
}

function requestFinished() {
  pending = Math.max(0, pending - 1);
  if (pending === 0) {
    clearTimeout(slowTimer);
    slowTimer = null;
    setSlow(false);
  }
}

export function setToken(value) {
  token = value;
}

/** Called when the server says our token is no longer valid (e.g. expired), so the app can log out. */
export function setUnauthorizedHandler(handler) {
  onUnauthorized = handler;
}

/** An error from the API, carrying the server's message and field errors (RFC 9457 problem details). */
export class ApiError extends Error {
  constructor(status, detail, fieldErrors) {
    super(detail);
    this.status = status;
    this.fieldErrors = fieldErrors || {};
  }
}

// While a sleeping server starts up, the hosting proxy can answer 502/503/504 (or drop the connection)
// before the app is ready. Those requests never reached the app, so they are retried with the
// "waking up" banner showing. Only for the hosted server: on a laptop, errors are reported at once.
const RETRY_STATUSES = new Set([502, 503, 504]);
const MAX_WAKE_RETRIES = 24; // x 5 s = up to 2 minutes, about how long a cold start takes on the free plan
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

export async function api(path, { method = 'GET', body } = {}) {
  let res;
  requestStarted();
  try {
    for (let attempt = 0; ; attempt++) {
      try {
        res = await fetch(API_URL + path, {
          method,
          headers: {
            'Content-Type': 'application/json',
            ...(token ? { Authorization: `Bearer ${token}` } : {}),
          },
          body: body === undefined ? undefined : JSON.stringify(body),
        });
      } catch (e) {
        // In a browser, the host's "not ready yet" reply has no CORS headers, so it shows up as a network
        // error rather than a 503. For the hosted server, treat that the same way: wait and retry.
        if (IS_LOCAL || attempt >= MAX_WAKE_RETRIES) {
          throw new ApiError(0, IS_LOCAL
            ? `Can't reach the server at ${API_URL}. Is the backend running and on the same Wi-Fi?`
            : "Can't reach the server. Check your internet connection and try again.");
        }
        setSlow(true);
        await sleep(5000);
        continue;
      }
      if (IS_LOCAL || !RETRY_STATUSES.has(res.status) || attempt >= MAX_WAKE_RETRIES) break;
      setSlow(true);
      await sleep(5000);
    }
  } finally {
    requestFinished();
  }
  if (res.status === 204) return null;
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    if (res.status === 401 && token) onUnauthorized();
    throw new ApiError(res.status, data?.detail || `Request failed (${res.status})`, data?.errors);
  }
  return data;
}

/** Builds "?a=1&b=2", skipping empty values. */
export function query(params) {
  const parts = Object.entries(params)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`);
  return parts.length ? `?${parts.join('&')}` : '';
}
