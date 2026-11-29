# Load test: concurrent real-time chat + REST API

Measured with [k6](https://k6.io) v1.8.3 using [`loadtest/chat-and-api.js`](../loadtest/chat-and-api.js).
Raw k6 output: [`loadtest/results/`](../loadtest/results/).

## What the test does

For 60 seconds, at the same time:

- **N students each hold an open WebSocket** (STOMP, the same protocol as the app) and send a chat message to a
  partner every 1.5 to 2.5 seconds. Every message carries its send time, so the partner measures real
  **end-to-end delivery latency**: client → server → database commit → push to the other client.
- **50 HTTP requests per second** of normal app traffic from random students: feed (40%), team finder (15%),
  people search by skill (20%), likes (10%), notification badge (10%), chat list (5%).

Before the timed part, `setup()` signs up the students, connects them in pairs, opens their chats and creates
300 posts, all through the public API.

## Results

| | 200 concurrent users | 500 concurrent users |
|---|---:|---:|
| WebSocket connections established | 200 / 200 (100%) | 499 / 500 (99.8%) |
| Chat messages sent | 6,074 | 15,040 |
| Chat messages delivered | 6,071 | 15,000 |
| Chat delivery latency, median | 6 ms | 5 ms |
| Chat delivery latency, p95 | 17 ms | 16 ms |
| Chat delivery latency, max | 87 ms | 76 ms |
| REST requests | 3,001 | 3,001 |
| REST response time, median | 5.4 ms | 5.6 ms |
| REST response time, p95 | 16 ms | 15 ms |
| HTTP errors | 0 | 0 |

All k6 thresholds passed in both runs (REST p95 < 300 ms, chat delivery p95 < 500 ms, < 1% errors,
> 99% WebSocket connections). The server log had no errors.

**About the gaps:** messages sent in the last moment before a socket closes at the end of the test can't be
delivered, which explains 3 messages at 200 users. At 500 users one WebSocket failed to connect on the load
generator's side (no error on the server), and the 40 undelivered messages are the ones addressed to that student.
Every connected student received every message sent to them.

## Environment (read the numbers with this in mind)

The Spring Boot server, PostgreSQL **and** the k6 load generator all ran on the **same 2-vCPU, 8 GB cloud dev
machine**, talking over localhost. The load generator competes with the server for CPU, while localhost hides
real network latency. So these are numbers for one modest machine, not a production benchmark.

## A real bug the load test found

The first run had 3 failed requests out of 4,001, all during setup. The server log showed
`duplicate key value violates unique constraint "skills_name_key"`: when many students saved a skill that didn't
exist yet **at the same moment**, each request checked "does 'java' exist?", saw no, and inserted it. The unique
constraint prevented bad data, but some students got an error instead of a saved profile.

- **Fix:** create skills with `INSERT ... ON CONFLICT (name) DO NOTHING`, then read them back
  ([`SkillRepository.insertIfMissing`](../backend/src/main/java/com/vitconnect/user/SkillRepository.java)).
- **Regression test:** [`ConcurrencyIntegrationTest`](../backend/src/test/java/com/vitconnect/ConcurrencyIntegrationTest.java)
  releases 20 threads at the same instant. It fails on the old code and passes on the new one. The same class proves
  that 20 simultaneous likes (each sent twice) count exactly 20, and that two students connecting to each other at
  the same moment always end up with exactly one connection.

After the fix: **0 errors in 4,001 requests** at 200 users and 0 in 5,051 at 500.

## Run it yourself

```bash
# backend running on :8080 first
k6 run -e BASE_URL=http://localhost:8080 -e USERS=200 -e HOLD_SECONDS=60 loadtest/chat-and-api.js
```
