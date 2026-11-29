# VIT-Connect

A networking platform for students across all VIT campuses (Vellore, Chennai, AP, Bhopal):
find people by skill, connect, chat in real time, post to a feed, and form hackathon/project teams.

- **backend/**: Java 21, Spring Boot, Spring Security (JWT), PostgreSQL, Flyway, WebSocket (STOMP)
- **mobile/**: React Native + Expo (Android) *(coming on Day 3)*

> Work in progress. This README is expanded on Day 4 with architecture, load-test results and screenshots.

## Run the backend locally (Windows)

1. Create the two databases (enter your PostgreSQL password when asked):
   ```powershell
   & "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -c "CREATE DATABASE vitconnect;"
   & "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -c "CREATE DATABASE vitconnect_test;"
   ```
2. Copy `backend/.env.example` to `backend/.env` and put your PostgreSQL password in it.
3. From the `backend` folder (the `mvnw.cmd` Maven wrapper is added once the first build is verified):
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
4. Open http://localhost:8080/swagger-ui.html to try the API.

Run the tests with `.\mvnw.cmd test`.

## API so far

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

Every error comes back in one format ([RFC 9457 problem details](https://www.rfc-editor.org/rfc/rfc9457)):

```json
{ "type": "about:blank", "title": "Not Found", "status": 404, "detail": "User not found", "instance": "/api/users/99" }
```
