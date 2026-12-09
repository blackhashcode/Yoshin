# Yoshin web dashboard

Clinician dashboard for the Yoshin prototype: patient list sorted by risk, patient detail with
trend charts, alerts (acknowledge / resolve), clinical notes and follow-up tasks. Sample data only.

Stack and rules: see [CLAUDE.md](CLAUDE.md). API contract: [docs/api-contract.md](../docs/api-contract.md).

## Run

Start the backend first (`docker compose up -d`, then `./gradlew bootRun --args='--spring.profiles.active=local'`
in `backend/`), then:

```
npm ci
npm run dev          # http://localhost:5173
```

In development the browser calls `/api/...` on the Vite server, which forwards to the backend
(`http://localhost:8080`; change it with `VITE_API_PROXY_TARGET`). For a build served elsewhere,
set `VITE_API_BASE_URL` to the backend's URL at build time and add the dashboard's origin to the
backend's `CORS_ALLOWED_ORIGINS`.

Sample logins are listed at the top of `backend/src/main/resources/db/seed/R__seed_sample_data.sql`.

## Scripts

| Script                            | Does                                                                     |
| --------------------------------- | ------------------------------------------------------------------------ |
| `npm run dev`                     | dev server with hot reload                                               |
| `npm run build`                   | type-check and production build into `dist/`                             |
| `npm run lint`                    | ESLint (type-aware)                                                      |
| `npm run typecheck`               | TypeScript only                                                          |
| `npm run format` / `format:check` | Prettier                                                                 |
| `npm test` / `test:watch`         | Vitest + React Testing Library + MSW                                     |
| `npm run coverage`                | tests with coverage report in `coverage/`                                |
| `npm run gen:api`                 | regenerate `src/api/schema.d.ts` from the running backend's OpenAPI spec |

Run `npm run gen:api` after any backend API change and commit the result; CI builds against the
committed types.

## Layout

```
src/
├── api/          # generated schema, typed client (token + refresh), TanStack Query hooks
├── features/     # auth, patients (list, detail, trends, notes), alerts, tasks
├── components/   # shared UI: pills, form fields, pagination, loading/error/empty states
├── i18n/         # en, bn, ja strings and date formatting
├── lib/          # small hooks (list state in the URL)
├── styles/       # design tokens (placeholder until the Stitch design)
└── test/         # MSW handlers mirroring the contract, fixtures, render helper
```

Notes:

- Sign-in tokens are kept in `sessionStorage` (cleared when the tab closes). Before a pilot, move the
  refresh token to an httpOnly cookie.
- Bangla and Japanese strings are first drafts; have native speakers review them.
