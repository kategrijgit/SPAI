# SPAI Database

## Overview

The SPAI application uses PostgreSQL 17 to store users, tasks and archived schedules.

## Database structure

- `users` — registered users and password hashes.
- `tasks` — active user tasks.
- `plans` — archived schedules.
- `plan_tasks` — snapshots of tasks in archived schedules.

## ER diagram

![Database schema](schema.png)

## Database configuration

| Parameter | Value |
|---|---|
| Database | smartplan |
| Username | smartplan |
| Host | localhost |
| Port | 5432 |
| Password | DB_PASSWORD from .env |

## Setup

Run the following commands from the project root.

1. Create a `.env` file and set `DB_PASSWORD`.
2. Start PostgreSQL:

    `docker compose up -d`

3. Initialize the database:

    `docker compose exec -T db psql -U smartplan -d smartplan -v ON_ERROR_STOP=1 --single-transaction < db/migrations/V1__initial_schema.sql`

Run the initial migration only once on an empty database.

## Testing

Run:

`docker compose exec -T db psql -U smartplan -d smartplan -v ON_ERROR_STOP=1 < db/tests/test_schema.sql`

The tests cover:

- User and task creation.
- Data retrieval and updates.
- Schedule archiving.
- Cascading deletion.
- Unique email validation.
- Foreign key validation.
- Time range validation.
- Required field validation.

Test records are rolled back after execution.

## Backend integration

The backend uses this schema directly: with the `postgres` profile, Flyway applies the
files from `db/migrations` on startup (they are packaged into the backend from this
folder). A database where V1 was applied manually is baselined as version 1.

Add schema changes as new files (`V2__description.sql`, ...). Never edit a migration
that has already been applied.

The backend is responsible for password hashing, authorization and updating the `updated_at` field.

## Security

Never commit the `.env` file or store plaintext user passwords.