# VIT-Connect

A networking platform for students across all VIT campuses (Vellore, Chennai, AP, Bhopal):
find people by skill, connect, chat in real time, post to a feed, and form hackathon/project teams.
Admins moderate the platform from an in-app console.

- **backend/**: Java 21, Spring Boot 3.5, Spring Security (JWT + roles), PostgreSQL, Flyway, WebSocket (STOMP)
- **mobile/**: React Native + Expo (Android, plus a web build), live chat and notifications over the same WebSocket

**Live demo:** https://vit-connect-sudev.onrender.com (free hosting: if nobody has used it for 15 minutes,
the first load takes about 2 minutes while the server wakes up). Deployment guide: [docs/deploy.md](docs/deploy.md).

## Highlights

- **Load-tested with k6:** 500 concurrent WebSocket chat users plus 50 REST requests/second on a single 2-vCPU
  machine. Chat delivery p95 16 ms, REST p95 15 ms, 0 HTTP errors. The load test also found a real race condition,
  now fixed and covered by a concurrency test. Details: [docs/load-test.md](docs/load-test.md).
- **Measured query optimisation:** feed first page 109 ms → 1 ms, name search 14 ms → 0.7 ms, N+1 queries
  17 → 3 statements per page, on 60k students and 200k posts. Method and full results:
  [docs/query-optimisation.md](docs/query-optimisation.md).
- **Cursor (keyset) pagination** for the feed: page 500 is as fast as page 1.
- **Concurrency-safe counters and constraints:** likes are idempotent (`ON CONFLICT DO NOTHING`), counters use
  atomic `SET n = n + 1` updates, and a unique index stops duplicate connection requests even when two students
  click at the same instant.
- **Real-time chat over WebSocket (STOMP)**: 1:1 and group chats, JWT checked on CONNECT, and messages
  pushed to members only after they're committed to the database.
- **Asynchronous notifications on a dedicated thread pool**: likes, comments and connection requests return
  immediately; notifications are created and pushed live in the background (`@Async` + after-commit events).
- **Role-based access control and moderation:** admins (set by the `ADMIN_EMAILS` setting, never by sign-up)
  get an in-app console with platform stats, a searchable list of all accounts, ban/unban, account deletion and
  deletion of any post or comment. A ban takes effect on the very next request, even though JWTs are stateless:
  banned ids are kept in an in-memory deny-list checked by the JWT filter and on every WebSocket frame. Every
  admin action is written to an audit log. Admins deliberately cannot read private chats.
- **One error format everywhere** ([RFC 9457 problem details](https://www.rfc-editor.org/rfc/rfc9457)), including
  security errors.
- **51 integration tests** against a real PostgreSQL database: end-to-end WebSocket tests, concurrency tests
  that fire 20 simultaneous requests, and tests that fail the build if the number of SQL queries per request grows.

## Run the backend locally (Windows)

1. Create the two databases (enter your PostgreSQL password when asked):
   ```powershell
   & "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -c "CREATE DATABASE vitconnect;"
   & "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -c "CREATE DATABASE vitconnect_test;"
   ```
2. Copy `backend/.env.example` to `backend/.env` and put your PostgreSQL password in it. Put your own VIT
   email in `ADMIN_EMAILS` to get the Admin tab.
3. From the `backend` folder (the first run downloads Maven itself, so you don't need to install it):
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
4. Open http://localhost:8080/swagger-ui.html to try the API.

Run the tests with `.\mvnw.cmd test`.

## Run the app on your phone (Expo Go)

1. Start the backend (above). Allow Java through Windows Firewall when asked.
2. Find your laptop's IP with `ipconfig` (IPv4 Address). On the phone's browser, `http://<IP>:8080/actuator/health`
   should show `{"status":"UP"}`. If it doesn't, the network blocks phone-to-laptop traffic: use your phone's hotspot.
3. In `mobile/`: copy `.env.example` to `.env` and set `EXPO_PUBLIC_API_URL=http://<IP>:8080`.
4. `npm install`, then `npx expo start`, and scan the QR code with the Expo Go app.

## API

| Method | Path | What it does |
|---|---|---|
| GET | `/api/auth/campuses` | VIT campuses and their student email domains |
| POST | `/api/auth/register` | Sign up with a VIT student email matching your campus, returns a JWT |
| POST | `/api/auth/login` | Log in, returns a JWT |
| GET | `/api/users/me` | My profile |
| PUT | `/api/users/me` | Update my profile and skills |
| GET | `/api/users/{id}` | Another student's profile |
| GET | `/api/users?q=&skill=&campus=&branch=&year=` | Search students across campuses |
| GET | `/api/skills?prefix=` | Skill autocomplete |
| POST | `/api/connections/users/{userId}` | Send a connection request (accepts theirs if they already asked) |
| POST | `/api/connections/{id}/accept` | Accept a request |
| DELETE | `/api/connections/{id}` | Decline, cancel or remove a connection |
| GET | `/api/connections` | My connections |
| GET | `/api/connections/requests` (`/sent`) | Requests I received (sent) |
| GET | `/api/connections/status/{userId}` | My connection status with a student |
| GET | `/api/posts?type=&campus=&skill=&authorId=&connectionsOnly=&teamStatus=&before=&limit=` | The feed, newest first, cursor-paged |
| POST | `/api/posts` | Create a post or a team request |
| GET / DELETE | `/api/posts/{id}` | Get a post / delete it (author, or any post for admins) |
| PATCH | `/api/posts/{id}/team-status` | Open or close my team request |
| POST / DELETE | `/api/posts/{id}/like` | Like / unlike (idempotent) |
| GET / POST | `/api/posts/{id}/comments` | List / add comments |
| DELETE | `/api/comments/{id}` | Delete my comment, any comment on my post, or any comment for admins |
| GET | `/api/conversations` | My chats, with last message and unread count |
| POST | `/api/conversations/direct/{userId}` | Open my 1:1 chat with a connection |
| POST | `/api/conversations/groups` | Create a group chat with my connections |
| GET / POST | `/api/conversations/{id}/messages` | History (newest first, `?before=`) / send |
| POST | `/api/conversations/{id}/read` | Mark messages as read |
| GET | `/api/notifications` | My notifications |
| GET | `/api/notifications/unread-count` | Unread badge count |
| POST | `/api/notifications/{id}/read`, `/api/notifications/read-all` | Mark as read |

### Admin (`ROLE_ADMIN` only; students get 403)

| Method | Path | What it does |
|---|---|---|
| GET | `/api/admin/stats` | Users, bans, posts, comments, messages, users per campus |
| GET | `/api/admin/users?q=&bannedOnly=&page=` | Every account with email, role, ban status and post count |
| POST | `/api/admin/users/{id}/ban`, `/unban` | Ban (logs them out immediately) / lift a ban |
| DELETE | `/api/admin/users/{id}` | Delete an account and everything it posted |
| GET | `/api/admin/actions` | Audit log of admin actions, newest first |

### Real-time (WebSocket + STOMP)

Connect to `ws://<host>:8080/ws` and send the JWT in the STOMP `CONNECT` frame as `Authorization: Bearer <token>`.

| Direction | Destination | What |
|---|---|---|
| send | `/app/chat.send` | `{"conversationId": 5, "content": "hi"}` |
| subscribe | `/user/queue/messages` | New messages in any of my chats |
| subscribe | `/user/queue/notifications` | Likes, comments, connection requests |
| subscribe | `/user/queue/errors` | Why a message I sent was rejected |

Every error comes back in one format:

```json
{ "type": "about:blank", "title": "Not Found", "status": 404, "detail": "User not found", "instance": "/api/users/99" }
```
