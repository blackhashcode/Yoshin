# Claude Code — Kickoff Prompts

Run these in order from the repository root. Each one is self-contained; paste it into Claude Code.
Claude Code reads `CLAUDE.md` automatically. Plugins' slash commands must be typed by you;
skills from installed plugins are picked up automatically when their description fits the task.
Tip: start each big step in plan mode, review the plan, then let it build.

---

## Prompt 1 — Backend scaffold
```
Read CLAUDE.md, backend/CLAUDE.md and everything in docs/. Then scaffold the backend in backend/:
- Spring Boot project (latest stable, Java 21, Gradle Kotlin DSL) with Web, Security, Data JPA,
  Validation, Flyway, PostgreSQL driver, springdoc-openapi, Actuator, Testcontainers.
- The modular package structure from backend/CLAUDE.md.
- application.yml + application-local.yml (gitignored; provide application-local.example.yml)
  pointing at the docker-compose PostgreSQL.
- Global problem-details error handler, pagination helper, UUID + auditing base entity.
- Health check at /actuator/health and Swagger UI at /swagger-ui.html.
Do not implement features yet. Show me the plan first, then build it, then run ./gradlew build.
```

## Prompt 2 — Schema and seed data
```
Using docs/data-model.md, write Flyway migrations for every table with constraints and the indexes
listed. Add JPA entities and repositories per module. Add a local-profile seed with sample data
only: 1 clinic, 2 clinicians, 12 patients with 14 days of varied check-ins (some stable, some
worsening, some missed), medications, family contacts, and alert_setting rows with clearly marked
placeholder values. Write Testcontainers tests that the migrations apply and repositories work.
```

## Prompt 3 — Auth and roles
```
Implement JWT auth per docs/api-contract.md: patient login (phone + PIN), staff login
(email + password), refresh tokens, /me. BCrypt hashing. Enforce role and ownership rules from
backend/CLAUDE.md (clinician → assigned patients only, patient → self, family → linked patient's
alerts only). Write MockMvc tests for 200/401/403 on each rule. Document everything in Swagger.
```

## Prompt 4 — Check-ins, rule engine, alerts
```
Implement the patient check-in, medication-log and exercise-session endpoints (idempotent on
client UUID), then the alert rule engine in the alert module:
- Rules from FR-8 in docs/requirements.md, thresholds read from alert_setting (never hard-coded).
- Run rules on each check-in and on a @Scheduled job for missed check-ins / doses.
- Create alert + alert_recipient rows for patient, assigned clinician and family contacts.
- Recalculate patient risk_level as described in docs/data-model.md.
Design the rule engine so new rules can be added as separate classes (strategy pattern).
Unit-test every rule for "triggers" and "does not trigger", plus an integration test of the
full check-in → alert → risk level flow.
```

## Prompt 5 — Sync and clinician endpoints
```
Implement /sync/push and /sync/pull per docs/api-contract.md (idempotent upserts, soft deletes,
serverTime watermark). Then implement the clinician dashboard endpoints: patient list sorted by
risk, detail, trends, medications, exercise plan, family contacts, alerts acknowledge/resolve,
notes, tasks, dashboard summary. Paginate every list. Tests for each endpoint including
authorization. Make sure Swagger shows request/response examples for all of them.
```

## Prompt 6 — CI/CD pipeline
```
Create GitHub Actions workflows in .github/workflows/:
1. backend.yml — on PRs and pushes to main touching backend/**: set up JDK 21 with Gradle cache,
   run ./gradlew build (includes tests; Testcontainers works on ubuntu-latest), upload test
   reports as artifacts. On main, build the Docker image from a backend/Dockerfile
   (multi-stage, non-root user) and push it to GitHub Container Registry tagged with the commit SHA.
2. web.yml — on changes to web-dashboard/**: Node LTS with npm cache, npm ci, lint, type-check,
   vitest run --coverage, vite build; upload the dist folder as an artifact.
3. mobile.yml — on changes to mobile/**: JDK 21, Gradle cache, ./gradlew lint testDebugUnitTest
   assembleDebug; upload the debug APK as an artifact.
Use path filters so each pipeline runs only when its folder changes. Add a pull request template
with a checklist (tests added, docs updated, Swagger updated). Do not add any AI attribution
anywhere. Also write docs/ci-cd.md explaining the pipelines and how to run the same checks locally.
```

## Prompt 7 — Web dashboard scaffold (Fahim & Member 3)
```
Read CLAUDE.md, web-dashboard/CLAUDE.md and docs/. Scaffold web-dashboard/ with Vite + React +
TypeScript (strict), Tailwind, React Router, TanStack Query, React Hook Form + Zod, Recharts,
react-i18next (en, bn, ja), Vitest + React Testing Library + MSW, ESLint + Prettier.
Add an npm script gen:api that generates types from http://localhost:8080/v3/api-docs with
openapi-typescript. Build, without visual polish yet: login, patient list (sorted by risk, search,
filter), patient detail with trend charts, alerts page with acknowledge, notes and tasks.
Write tests for each screen (loading, error, empty, data states).
```

## Prompt 8 — Mobile scaffold (Tausif)
```
Read CLAUDE.md, mobile/CLAUDE.md and docs/. Scaffold mobile/ as a Kotlin Android app:
Jetpack Compose + Material 3, Navigation, Hilt, Room, WorkManager, Retrofit + Kotlinx
Serialization, DataStore. Min SDK 26. Implement offline-first per mobile/CLAUDE.md:
- Login (phone + PIN), home screen with today's status and sync indicator.
- Daily check-in flow, one question per screen, large buttons, saves to Room first.
- Emergency screen with one-tap call, works offline.
- SyncWorker for /sync/push and /sync/pull with retry and backoff.
- strings.xml in English and Bangla (Japanese placeholders).
API base URL from local.properties via BuildConfig. Tests: ViewModel unit tests, Room tests,
sync tests with MockWebServer, Compose UI test for the check-in flow.
```

## Prompt 9 — Apply Stitch design (after features work)
```
Use the Stitch MCP to fetch the design for <screen name>. Extract only layout, colours, spacing
and typography. Put tokens in web-dashboard/src/styles/tokens.css (or the Compose theme in
mobile/), update shared components, then restyle <screen name>. Remove placeholder text,
inline styles, unused assets and duplicate markup. Keep all existing tests passing.
```

## Prompt 10 — Review before a PR
```
Review my changes on this branch against CLAUDE.md, the folder CLAUDE.md and docs/: correctness,
authorization gaps, missing tests, N+1 queries, error handling, i18n strings, and whether
docs/api-contract.md and Swagger are up to date. List issues by severity, then fix the ones I approve.
```
