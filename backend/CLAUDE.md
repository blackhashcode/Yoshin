# backend/ — Spring Boot API

## Stack
- Java 21, Spring Boot (latest stable), Gradle (Kotlin DSL)
- Spring Web, Spring Security (JWT, stateless), Spring Data JPA (Hibernate), Bean Validation
- PostgreSQL 16 (local via `docker-compose.yml`), Flyway migrations
- springdoc-openapi → Swagger UI at `/swagger-ui.html`, spec at `/v3/api-docs`
- Testing: JUnit 5, Mockito, Spring Boot Test + MockMvc, Testcontainers (PostgreSQL)
- No Prisma (it is a Node.js ORM). JPA + Flyway is the Java equivalent.

## Package structure (modular monolith)
```
com.yoshin
├── auth/        # login, JWT, roles
├── patient/     # patient profile, medications, contacts
├── checkin/     # daily check-ins
├── exercise/    # exercise plans & sessions
├── alert/       # rule engine, alerts, alert settings
├── clinician/   # notes, follow-up tasks
├── sync/        # offline sync push/pull for mobile
└── common/      # errors, pagination, auditing, config
```
Inside each module: `api/` (controllers, DTOs), `domain/` (entities), `service/`, `repository/`.

## Rules
- Entities never leave the service layer; controllers use DTOs (Java records).
- Entities reference other tables by UUID column (`patientId`), not `@ManyToOne`. This keeps
  modules decoupled, avoids lazy-loading/N+1 surprises and matches the IDs mobile sync sends.
  Join in JPQL when needed (`join Patient p on p.id = a.patientId`).
- All IDs are UUIDs. Mobile generates IDs for offline-created records; endpoints are idempotent.
- Every table has `created_at`, `updated_at`; synced tables also have `deleted_at` (soft delete).
- Schema changes only through new Flyway files: `V<n>__<description>.sql`. Never edit an applied one.
- Consistent error format (RFC 9457 problem details) via a global `@ControllerAdvice`.
- Every list endpoint is paginated (`page`, `size`, `sort`).
- Authorization: clinicians access only their assigned patients; patients only themselves;
  family members only alerts of their linked patient. Test these rules.
  - Role per URL area is in `common/config/SecurityConfig` (mirror the "Who" column of the contract).
  - Ownership: every patient-scoped service method calls `PatientAccessPolicy`
    (`requireClinicalAccess` / `requireAlertAccess` / `alertPatientIds`). Never trust an ID from the
    request without it.
  - Controllers get the caller with `@AuthenticationPrincipal CurrentUser user` (`auth/security`).
  - API tests use `@ApiIntegrationTest` and `TestAccounts` (`src/test/.../support`) to create users
    of each role and mint tokens.
- Login lockout (`LoginAttemptLimiter`) is in memory: fine for one instance, move it to the DB or
  Redis before scaling out.
- Alert rule thresholds are read from the `alert_setting` table, never hard-coded.
  - Rule engine: `alert/service/AlertEngine` runs every `AlertRule` bean for a `RuleTrigger`
    (CHECK_IN, MEDICATION_LOG, SCHEDULED), stores the alerts and recipients, then recalculates the
    risk level (`RiskLevelService`).
  - To add a rule: one `@Component` class in `alert/service/rules` implementing `AlertRule`. Keep it
    pure (read only the `RuleContext`), return empty when a threshold is missing, and add a unit test
    with "triggers" and "does not trigger" cases (`RuleFixtures` builds contexts). If it needs new
    data, load it in `RuleContextFactory`. Document it in docs/data-model.md ("Alert rules").
  - The periodic job (`MissedActivityJob`, every 15 min) runs on every instance; add a lock
    (e.g. ShedLock) before running more than one.
- Offline sync: `/sync/push` stores each item through the same service as the single-record endpoint
  (`CheckInService`, `MedicationLogService`, `ExerciseSessionService`), one transaction per item, so
  rules and idempotency behave the same online and offline. New synced record types follow that
  pattern; `/sync/pull` must return soft-deleted rows when `since` is given.
- Lists that sort on computed values (e.g. the patient list) map `sort` keys through a whitelist;
  never concatenate client input into JPQL.
- Accounts a clinician creates get a random PIN from `InitialPinGenerator`, returned once and stored
  only as a BCrypt hash.
- Seed sample data with a `local` profile only: `db/seed/R__seed_sample_data.sql` (Flyway adds
  `db/seed` only under the `local` profile). Sample logins are listed at the top of that file.
- Annotate every controller with OpenAPI annotations (summary, responses, examples).
  `@ApiResponse(content = @Content(examples = ...))` would normally drop the response schema;
  `common/config/ResponseSchemaCustomizer` puts it back from the return type, and a test fails if
  any success response has no schema (the web app generates its types from the spec).

## Testing
- Unit tests for services and the rule engine (every rule: triggers / does not trigger).
- MockMvc tests for controllers, including 401/403 cases.
- Testcontainers integration tests for repositories and the sync endpoints.
- `./gradlew test` must pass before a PR.

## Run
```
docker compose up -d          # from repo root
./gradlew bootRun --args='--spring.profiles.active=local'
```
