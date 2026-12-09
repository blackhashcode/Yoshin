# Yoshin (養心)

Cardiac home-rehabilitation prototype: an Android check-in app for patients, a rule engine that
raises alerts, and a web dashboard for clinicians. **Sample data only — never real patient data.**

- Project guide: [CLAUDE.md](CLAUDE.md)
- Requirements, data model, API contract: [docs/](docs/)

## Quick start (backend)

```
cp .env.example .env                      # adjust values
docker compose up -d                      # PostgreSQL on localhost:5432
cp backend/src/main/resources/application-local.example.yml backend/src/main/resources/application-local.yml
cd backend
./gradlew bootRun --args='--spring.profiles.active=local'
```

- Health: http://localhost:8080/actuator/health
- Swagger UI: http://localhost:8080/swagger-ui.html
