# SPAI Frontend

React + Vite frontend for the existing SPAI Spring Boot API.

## Run locally
1. Start the backend on http://127.0.0.1:8080 (local Spring profile).
2. In this directory run `npm install`.
3. Copy `.env.example` to `.env` if you need a different API URL.
4. Run `npm run dev` and open the URL printed by Vite.

## Included
- Login and registration
- Overview dashboard and task stats
- Calendar week view
- Create, edit, complete and delete tasks
- AI plan generation with clarification step
- Archive plan snapshots
- Responsive desktop/mobile layout

The API contract is based on `docs/api.md`. The browser stores the JWT in localStorage.
