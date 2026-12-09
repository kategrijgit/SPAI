# Backend API

The local backend listens on `http://127.0.0.1:8080`. Except for health and
authentication, API routes require a JWT in the `Authorization: Bearer <token>`
header.

## Health

`GET /api/health`

Public. Returns `{"status":"UP","service":"SmartPlan AI backend"}`.

## Authentication

### Register

`POST /api/auth/register`

```json
{"lastName":"Example","email":"user@example.com","password":"secret123"}
```

### Login

`POST /api/auth/login`

```json
{"email":"user@example.com","password":"secret123"}
```

Both routes return a JWT and public user data. Password hashes are never returned.

### Current user

`GET /api/auth/me`

Requires a JWT. Returns the token subject as `userId` and the account email.

## Calendar tasks

Both routes require a JWT and operate only on the current user's tasks.

### Read tasks

`GET /api/tasks`

Returns tasks ordered by date and start time:

```json
[
  {
    "id":"1710000000000",
    "title":"Prepare a presentation",
    "date":"2026-12-06",
    "start":"10:00",
    "end":"11:30",
    "note":"",
    "done":false
  }
]
```

### Replace tasks

`PUT /api/tasks/batch`

The body is the complete task list for the current user. Tasks omitted from the
body are deleted for that user; an empty array clears only that user's calendar.
IDs must be unique, times use `HH:mm`, and end time must be after start time.

## AI plan generation

`POST /api/plans/generate`

Requires a JWT and an `OPENROUTER_API_KEY` in the backend process environment.

```json
{"prompt":"Plan my study week","clarification":"I am free after 18:00"}
```

The response `status` is `ok`, `clarify`, or `error`. Successful responses include
generated tasks; clarification responses include questions. Generated plans are
returned to the caller but are not automatically archived.

## Plan history

Both routes require a JWT. Plans are stored per account in the local database.

### List archived plans

`GET /api/plans/history`

Returns the current user's plans newest first.

### Archive a plan snapshot

`POST /api/plans/archive`

```json
{
  "id":"plan-1710000000000",
  "title":"Schedule snapshot",
  "createdAt":"6.12.2026, 18:00:00",
  "tasksCount":4,
  "completedCount":2,
  "sampleTasks":["Read chapter 1","Finish API"]
}
```

The server generates its own archive ID and timestamp, associates the record with
the authenticated user, and returns the saved record. Client-provided `id` and
`createdAt` values are accepted for compatibility but are not trusted or stored.

## Local database and secrets

The `local` profile uses a file-backed H2 database at `backend/data/smartplan.mv.db`.
JWT signing requires `JWT_SECRET` (Base64 encoding of at least 32 random bytes).
AI generation requires `OPENROUTER_API_KEY`. Set both in the PowerShell process
that starts the backend; do not commit either secret.

The PostgreSQL profile still requires database setup and schema migrations before
it can be used as a deployed database.
