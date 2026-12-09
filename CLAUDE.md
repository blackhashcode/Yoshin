# Yoshin (養心) — Project Guide for Claude Code

Yoshin is a cardiac home-rehabilitation system. Patients do a 1-minute daily check-in on an
Android app; a rule engine raises alerts; clinicians monitor patients on a web dashboard.
This repository holds the **prototype**. All data is **sample data only — never real patient data.**

Read these before writing code:
- `docs/requirements.md` — functional & non-functional requirements, prototype scope
- `docs/data-model.md` — entities, fields, relationships (source of truth for the DB)
- `docs/api-contract.md` — REST endpoints shared by mobile and web (source of truth for the API)

If code and docs disagree, stop and ask which one is right. Update the docs in the same change
when the contract changes.

## Team & ownership

| Folder | Owner | Stack |
|---|---|---|
| `mobile/` | Tausif | Kotlin, Jetpack Compose, Room, WorkManager, Retrofit |
| `web-dashboard/` | Fahim, [Member 3] | React, Vite, TypeScript, Tailwind, TanStack Query, Recharts |
| `backend/` | Shared | Java 21, Spring Boot (latest stable), Spring Security (JWT), Spring Data JPA, Flyway, PostgreSQL |
| `docs/` | Everyone | Markdown |

Each folder has its own `CLAUDE.md` with stack-specific rules. Read it when working there.

## Repository layout

```
yoshin/
├── CLAUDE.md
├── .claude/settings.json      # shared Claude Code settings (no commit attribution)
├── docker-compose.yml         # local PostgreSQL (+ pgAdmin)
├── docs/
├── backend/
├── mobile/
├── web-dashboard/
└── .github/workflows/         # CI (see docs/prompts.md, prompt 6)
```

## Build order

1. Backend first: schema (Flyway) → entities → services → controllers → OpenAPI docs → tests.
2. Then mobile and web in parallel, against the running backend and its Swagger UI.
3. Front-end visual design comes last (Stitch). Import only layout and design tokens; discard
   generated boilerplate, placeholder text and unused assets.

## Engineering rules (all folders)

- **Scale-ready, not over-engineered.** Modular monolith in the backend (one deployable,
  clear packages per module). Stateless API, pagination on every list endpoint, DB indexes on
  foreign keys and query fields, config via environment variables. No microservices yet.
- **Contract first.** New or changed endpoints go into `docs/api-contract.md` and the
  OpenAPI annotations in the same change.
- **Tests with every feature.** No feature is done without tests (see each folder's CLAUDE.md).
- **Security.** Never commit secrets; use `.env` files (gitignored) and `application-local.yml`.
  Role-based access is enforced on the backend, never only in the UI.
- **Clinical logic is configurable.** Alert thresholds are settings, not hard-coded numbers.
  Default values marked `TBD` must be confirmed by a clinician before any pilot.
- **i18n.** User-facing strings are never hard-coded: English, Bangla, Japanese.
- **Small, reviewable changes.** One feature per branch; keep PRs focused.

## Git rules — IMPORTANT

- **Never add Claude as an author or co-author.** Do not add `Co-Authored-By: Claude …`
  trailers, "Generated with Claude Code" lines, or any AI attribution to commit messages,
  PR titles or PR descriptions. Commits are authored by the developer's own git identity.
- Do not change `git config` user name or email.
- Only commit or push when the developer asks.
- Branch names: `backend/<feature>`, `mobile/<feature>`, `web/<feature>`, `docs/<topic>`.
- Commit messages: Conventional Commits, e.g. `feat(backend): add check-in endpoint`,
  `fix(mobile): sync retry on reconnect`, `test(web): patient list sorting`.
- Merge into `main` only through pull requests with CI passing.

## Tools, skills and plugins

Use installed skills, plugins and MCP servers when they fit the task:
- Architecture / design decisions → an architecture or system-design skill if available.
- Writing tests or test plans → a testing skill if available.
- Reviewing a change before PR → a code-review skill if available.
- Docs, READMEs, runbooks → a documentation skill if available.
- UI work → the Stitch MCP for design reference only (see Build order, step 3).
Slash commands from plugins must be typed by the developer; suggest one when it would help.

## Local development

- `docker compose up -d` starts PostgreSQL on `localhost:5432`.
- Backend runs on `http://localhost:8080`; Swagger UI at `/swagger-ui.html`.
- Android emulator reaches the backend at `http://10.0.2.2:8080`; a real phone on the same
  Wi-Fi uses the laptop's LAN IP. Cleartext HTTP is allowed in debug builds only.
- Web dashboard runs on `http://localhost:5173`.
