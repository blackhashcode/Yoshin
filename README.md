# Yoshin (養心)

Cardiac home-rehabilitation prototype: an Android check-in app for patients, a rule engine that
raises alerts, and a web dashboard for clinicians. **Sample data only — never real patient data.**

- Requirements, data model, API contract: [docs/](docs/)

## Team

| Member | GitHub | Area |
|---|---|---|
| Tausif | [@blackhashcode](https://github.com/blackhashcode) | Android patient app (`mobile/`), backend |
| Mim | [@Afsanameem0](https://github.com/Afsanameem0) | Clinician web dashboard (`web-dashboard/`), including the Stitch design |
| Fahim | | Clinician web dashboard (`web-dashboard/`) |

The backend (`backend/`) and the docs are shared by the whole team. Ownership per folder is in
[CLAUDE.md](CLAUDE.md).

## Quick start (backend)

```
cp .env.example .env                      # adjust values
docker compose up -d                      # PostgreSQL on localhost:5432
cp backend/src/main/resources/application-local.example.yml backend/src/main/resources/application-local.yml
cd backend
./gradlew bootRun --args='--spring.profiles.active=local'
```

**Port 5432 already taken?** (e.g. a PostgreSQL installed directly on Windows, or another
project's container) Add `POSTGRES_PORT=<free port>` (e.g. `5434`) to `.env`, run
`docker compose up -d` again, and use the same port in the `url` of `application-local.yml`.

Sample logins for the `local` profile are listed at the top of
`backend/src/main/resources/db/seed/R__seed_sample_data.sql`.

- Health: http://localhost:8080/actuator/health
- Swagger UI: http://localhost:8080/swagger-ui.html
