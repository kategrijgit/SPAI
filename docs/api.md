# Backend API

The backend listens on `http://127.0.0.1:8080`. Except for health and
authentication, API routes require a JWT in the `Authorization: Bearer <token>`
header. Tokens are valid for 1 hour.

Errors are returned as JSON with a Polish message that the frontend shows to the user:

```json
{"status":400,"message":"Godzina zakończenia musi być późniejsza niż godzina rozpoczęcia"}
```

## Health

`GET /api/health`

Public. Returns `{"status":"UP","service":"SmartPlan AI backend"}`.

## Authentication

### Register

`POST /api/auth/register`

```json
{"lastName":"Example","email":"user@example.com","password":"secret123"}
```

The password must have at least 6 characters. Emails are case-insensitive;
registering an existing email returns HTTP 409.

### Login

`POST /api/auth/login`

```json
{"email":"user@example.com","password":"secret123"}
```

Both routes return a JWT and public user data. Password hashes are never returned:

```json
{"token":"eyJ...","user":{"id":1,"lastName":"Example","email":"user@example.com"}}
```

### Current user

`GET /api/auth/me`

Returns `{"id":1,"lastName":"Example","email":"user@example.com"}`.

## Calendar tasks

Both routes operate only on the current user's tasks.

### Read tasks

`GET /api/tasks`

Returns tasks ordered by date and start time:

```json
[
  {
    "id":"12",
    "title":"Prepare a presentation",
    "date":"2026-12-06",
    "start":"10:00",
    "end":"11:30",
    "note":"",
    "done":false
  }
]
```

### Save tasks

`PUT /api/tasks/batch`

The body is the complete task list for the current user. The response is the saved
list in the same format as `GET /api/tasks`.

- A task whose `id` matches one of the user's tasks is updated (the ID stays the same).
- A task with `id: null` (or an unknown ID) is created; the server assigns its ID.
- The user's tasks missing from the body are deleted; an empty array clears the calendar.
- IDs in one request must be unique, times use `HH:mm`, and the end time must be after the start time.

## AI plan generation

`POST /api/plans/generate`

Requires an `OPENROUTER_API_KEY` in the backend process environment.

```json
{
  "prompt":"Zaplanuj mi tydzień nauki",
  "clarification":"Jestem wolny po 18:00",
  "busy":[{"title":"Wykład","date":"2026-12-10","start":"10:00","end":"12:00"}],
  "previousPlan":null,
  "change":null
}
```

Only `prompt` is required.

- `busy` — slots already in the user's calendar; the AI plans around them (at most 100 are sent to the model).
- `previousPlan` + `change` — edit a plan proposed earlier: send that plan and the requested change
  (e.g. `"przesuń basen na 18:00"`); the AI returns the whole plan with only that change applied.

The response `status` is `ok`, `clarify`, or `error`:

- `ok` — `tasks` contains the generated tasks (not saved yet; the frontend adds them with `PUT /api/tasks/batch`).
  Assumptions the AI made (day, duration) are written in each task's `note`, starting with `Założenie:`;
- `clarify` — `questions` contains at most 2 questions; send the answers in `clarification` with the same `prompt`;
- `error` — `message` describes the problem in Polish, e.g. that the request is not about planning time.

## Plan history

### List archived plans

`GET /api/plans/history`

Returns the current user's plans, newest first:

```json
[
  {
    "id":"3",
    "title":"Tydzień 50",
    "createdAt":"2026-12-09T16:32:00.123Z",
    "tasksCount":2,
    "completedCount":1,
    "sampleTasks":["Read chapter 1","Finish API"],
    "tasks":[{"id":"7","title":"Read chapter 1","date":"2026-12-10","start":"10:00","end":"11:00","note":"","done":true}]
  }
]
```

`createdAt` is an ISO-8601 UTC timestamp. `tasks` is the full copy of the calendar at
the time of archiving (from the `plan_tasks` table).

### Archive the current calendar

`POST /api/plans/archive`

```json
{"title":"Tydzień 50"}
```

The server copies all of the user's current tasks into a new plan and returns it.
Archiving an empty calendar returns HTTP 400.

### Delete an archived plan

`DELETE /api/plans/history/{id}`

Returns HTTP 204. A plan that does not exist or belongs to another user returns HTTP 404.

## Settings (desktop app)

### Read settings

`GET /api/settings`

```json
{"desktop":true,"aiKeyConfigured":true,"aiKeySource":"built-in","aiKeyPreview":"sk-or-v1…beef"}
```

`aiKeySource` is `settings` (saved in the app), `environment` (`OPENROUTER_API_KEY`), `built-in`
(embedded when the app was built) or `null`. The key is resolved in that order.

### Change or remove the OpenRouter key

`PUT /api/settings/ai-key` with `{"key":"sk-or-v1-…"}`, `DELETE /api/settings/ai-key`.
Only in the desktop app (`desktop: true`); otherwise HTTP 403 — on a server set `OPENROUTER_API_KEY`.

### Close the desktop app

`POST /api/app/shutdown` — HTTP 202, the app stops half a second later. Desktop app only.

## Frontend

The backend serves `frontend/` (copied into the jar at build time) at `http://localhost:8080/`,
so the app and the API share one address. `frontend/js/config.js` uses `/api` in that case and
`http://127.0.0.1:8080/api` when `index.html` is opened from disk.

## Desktop mode

Started from the packaged app (`-Dspai.desktop-launch=true`), with `--desktop`, or without `JWT_SECRET`,
the backend prepares itself: data folder `~/.smartplan` (override with `SPAI_HOME`) with the H2 database,
a generated JWT secret and logs; port 8080 or a free one; opens the browser; and if the app is
already running it just opens the running copy.

## Databases and secrets

- Profile `local` (default): file-backed H2 database at `backend/data/smartplan.mv.db`;
  tables are created by Hibernate.
- Profile `postgres`: PostgreSQL from `docker-compose.yml`; the schema is created by
  Flyway from `db/migrations` (`V1__initial_schema.sql`, then any later `V2__...`).

JWT signing requires `JWT_SECRET` (Base64 encoding of at least 32 random bytes).
AI generation requires `OPENROUTER_API_KEY`. The `run-local` scripts set both;
do not commit either secret.

CORS: by default the API accepts requests from `http://localhost:*`, `http://127.0.0.1:*`
and from `index.html` opened directly from disk (origin `null`). Override with the
`CORS_ALLOWED_ORIGINS` environment variable (comma-separated patterns).
