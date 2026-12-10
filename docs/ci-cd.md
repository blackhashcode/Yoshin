# CI/CD

Three GitHub Actions workflows in `.github/workflows/`, one per app. Each runs only when its own
folder (or its own workflow file) changes, on pull requests and on pushes to `main`. A newer push
to the same branch cancels the older run. Every workflow can also be started by hand from the
Actions tab (**Run workflow**).

Merge into `main` only through a pull request with the relevant checks green. The pull request
template (`.github/pull_request_template.md`) holds the review checklist: tests, docs, Swagger.

| Workflow | Runs when | Does | Artifacts |
|---|---|---|---|
| `backend.yml` | `backend/**` changes | JDK 21 + Gradle cache, `./gradlew build` (compile + all tests). On `main` only: Docker image pushed to GHCR | `backend-test-reports` |
| `web.yml` | `web-dashboard/**` changes | Node LTS + npm cache, `npm ci`, lint, type-check, Vitest with coverage, Vite build | `web-dist`, `web-coverage` |
| `mobile.yml` | `mobile/**` changes | JDK 21 + Gradle cache, installs `platforms;android-37.1`, `./gradlew lint testDebugUnitTest assembleDebug` | `mobile-debug-apk`, `mobile-reports` |

Artifacts are kept for 14 days and are downloadable from the run's summary page.

## Backend

1. **Build and test** (every PR and push). `./gradlew build` compiles and runs the unit, MockMvc and
   Testcontainers tests. Testcontainers starts PostgreSQL 16 in Docker, which `ubuntu-latest`
   provides, so no database service is configured. The HTML report and JUnit XML are uploaded even
   when tests fail.
2. **Docker image** (pushes to `main` only, after the build passes). Builds `backend/Dockerfile` and
   pushes `ghcr.io/<owner>/yoshin-backend:<commit-sha>`. It logs in with the workflow's own
   `GITHUB_TOKEN` (`packages: write`), so no secret has to be set up. New GHCR packages are private;
   change the visibility in the package settings if needed.

Gradle's cache is written only by `main` builds; pull requests read it. This keeps the cache from
filling up with branch-specific entries.

### The image

`backend/Dockerfile` is a two-stage build:
- **build**: `eclipse-temurin:21-jdk`, downloads dependencies (cached layer), runs `bootJar`
  (tests already ran in CI) and extracts the jar into Spring Boot layers.
- **runtime**: `eclipse-temurin:21-jre`, copies the layers, runs as the non-root user `yoshin`,
  listens on 8080.

No configuration or secrets are baked in. Pass them as environment variables when running:

| Variable | Purpose | Default |
|---|---|---|
| `DB_URL` | JDBC URL | `jdbc:postgresql://localhost:5432/yoshin` |
| `POSTGRES_USER` / `POSTGRES_PASSWORD` | DB credentials | `yoshin` / none |
| `JWT_SECRET` | token signing key (required) | none |
| `CORS_ALLOWED_ORIGINS` | web dashboard origin(s) | `http://localhost:5173` |
| `ALERT_SCHEDULER_ENABLED` | run the missed check-in / dose job | `true` |
| `PORT` | HTTP port | `8080` |

The image never runs the `local` profile, so the sample seed data is not loaded.

## Web dashboard and mobile

Both workflows start with a small "Detect project" job that skips the build when the app folder has
no project (`web-dashboard/package.json`, `mobile/gradlew`). Both apps exist now, so the build
always runs; the check only matters for a fresh fork or a branch without the app.

Web: the workflow uses the `package.json` scripts `lint`, `typecheck` and `build`, plus Vitest with
`@vitest/coverage-v8`. `package-lock.json` is committed (`npm ci` and the cache need it).

Mobile: the Android SDK comes preinstalled on `ubuntu-latest`. The workflow adds the platform the
app compiles against (API 37.1), because the runner image may not have it yet. Unit tests include
Robolectric (Room, WorkManager, Compose UI), so no emulator is needed in CI. The Gradle wrapper is
committed with LF line endings and the executable bit; `local.properties` stays gitignored, and
the build falls back to `http://10.0.2.2:8080/` for the API base URL.

Neither app is deployed yet: the web build (`web-dist`) and the debug APK (`mobile-debug-apk`) are
only kept as run artifacts.

## Running the same checks locally

Backend (Docker Desktop must be running for Testcontainers):

```
cd backend
./gradlew build                      # same as CI; report: build/reports/tests/test/index.html
docker build -t yoshin-backend .     # same image as CI
docker run --rm -p 8080:8080 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/yoshin \
  -e POSTGRES_USER=yoshin -e POSTGRES_PASSWORD=<from your .env> \
  -e JWT_SECRET=<at least 32 random bytes> yoshin-backend
```

Use the host port of your compose database (`POSTGRES_PORT` in `.env`, default `5432`).

Web dashboard:

```
cd web-dashboard
npm ci
npm run lint
npm run typecheck
npx vitest run --coverage
npm run build
```

Mobile:

```
cd mobile
./gradlew lint testDebugUnitTest assembleDebug   # APK: app/build/outputs/apk/debug/
```

To check a workflow file before pushing, [`actionlint`](https://github.com/rhysd/actionlint) catches
syntax and expression errors.
