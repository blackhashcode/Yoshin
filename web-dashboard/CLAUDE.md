# web-dashboard/ — Clinician web app

## Stack
- React + Vite + TypeScript (strict mode)
- Tailwind CSS; design tokens in `src/styles/tokens.css` (from Stitch, see below)
- React Router, TanStack Query (server state), React Hook Form + Zod (forms & validation)
- Recharts (trend charts), react-i18next (English, Bangla, Japanese)
- API types generated from the backend OpenAPI spec with `openapi-typescript`
  (`npm run gen:api` reads `http://localhost:8080/v3/api-docs`). Never hand-write API types.
- Testing: Vitest + React Testing Library + MSW (mock API); Playwright for end-to-end later
- Lint/format: ESLint + Prettier

## Structure
```
src/
├── api/          # generated types + fetch client + TanStack Query hooks
├── features/
│   ├── auth/
│   ├── patients/     # list (sorted by risk), detail, registration
│   ├── alerts/
│   ├── tasks/        # notes & follow-up tasks
│   └── settings/     # alert thresholds
├── components/   # shared UI (Button, StatusPill, Table, Card…)
├── i18n/
├── styles/
└── test/         # MSW handlers, test utils
```

## Rules
- Status is never shown by colour alone: pill text says "High risk" / "Watch" / "Stable".
- Lists are paginated and sorted by risk by default; the server does the sorting.
- Role checks happen on the backend; the UI only hides what the user cannot use.
- No `any`. Components small and typed; data fetching only through `src/api` hooks.

## Using Stitch output
- Build screens against the API first with plain Tailwind; apply Stitch design afterwards.
- From Stitch keep only: layout structure, colours, spacing, typography → `tokens.css` and
  shared components. Delete generated placeholder text, inline styles, unused assets and
  duplicate markup. Convert to typed React components that use our hooks.

## Testing
- Vitest + RTL test for every feature screen (renders, loading, error, empty states).
- MSW handlers mirror `docs/api-contract.md`.
- `npm run test` and `npm run lint` must pass before a PR.
