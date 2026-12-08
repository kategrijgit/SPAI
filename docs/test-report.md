# Backend test report

**Date:** 2026-12-06
**Branch:** `backend-updates`
**Environment:** Windows 11, Eclipse Temurin Java 21.0.13.1, Maven Wrapper 3.10.1, local H2 database

## Automated tests

Command: `./mvnw.cmd test`

- Final result: **BUILD SUCCESS**.
- 11 tests total: 10 passed, 1 skipped, 0 failures, 0 errors.
- The skipped test is `AiLiveTest`; it is opt-in and requires `RUN_AI_LIVE_TEST=true`.
- The first run exposed a stale security assertion: an unauthenticated business API request now correctly returns HTTP 401, while the old test expected 403. The test was updated to assert 401, and the next run passed.
- Added `invalidTaskBatchesReturnBadRequestWithoutChangingTasks`: it checks the HTTP 400 response for both invalid time ranges and duplicate IDs, then confirms no task was saved. Integration tests use an in-memory H2 database and a test-only JWT secret, so Maven tests do not alter local data or need the real JWT secret.

## Manual API checks

All checks were run against the local backend on `127.0.0.1:8080` using a dedicated test account. No real user credentials or API keys are recorded here.

- `GET /api/health`: **UP**.
- Registration and login: **passed**; a JWT was returned.
- `GET /api/auth/me` with the JWT: **passed**.
- `PUT /api/tasks/batch` and `GET /api/tasks`: **passed**; two tasks were saved and read back.
- Task validation: **passed**; a task whose end time preceded its start time and a batch with duplicate IDs both returned HTTP 400, and the saved task count stayed at two. This check also found and fixed an error-dispatch security rule that had changed application errors to HTTP 403; ordinary public access to `/error` remains protected (HTTP 401).
- `POST /api/plans/archive` and `GET /api/plans/history`: **passed**; one archive was saved and read back.
- Restart persistence check: **passed**; after restarting the backend, login still worked and the test account's two tasks and one archive were still present.
- Authorization and account isolation: **passed**; anonymous `GET /api/tasks` returned HTTP 401, while a newly registered account saw zero tasks and zero history entries. The existing test account still saw its two tasks and one archive.
- AI plan generation through OpenRouter: **passed** once; the endpoint returned `status=ok` with two generated tasks.

## Not covered yet

- Browser/front-end acceptance testing and testing by project participants have not been done.
- PostgreSQL has not been configured or tested; these checks used H2.
- The live AI test remains skipped in the automated Maven suite. The manual AI API smoke check above is a separate successful check.

## Follow-up

Record participant tests separately with anonymized participant IDs, scenarios, outcomes, and usability feedback. Do not mark the project's acceptance criteria complete until those results have been collected and compared with the project requirements.
