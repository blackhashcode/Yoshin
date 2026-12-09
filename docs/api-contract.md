# Yoshin — API Contract (v1)

Base URL: `/api/v1`. JSON only. Auth: `Authorization: Bearer <JWT>` except `/auth/*`.
Errors: RFC 9457 problem details `{ type, title, status, detail, instance, errors? }`.
Lists: `?page=0&size=20&sort=field,desc` → `{ content: [...], page, size, totalElements, totalPages }`.
Timestamps: ISO-8601 UTC. IDs: UUID (mobile may generate them for offline records).
The live, authoritative spec is Swagger UI: `http://localhost:8080/swagger-ui.html`.

## Auth
| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/auth/patient/login` | public | `{ phone, pin }` → tokens. Used by PATIENT and FAMILY accounts; the role in `user` decides access. Phone in E.164 (`+8801700000001`), PIN 4–6 digits |
| POST | `/auth/staff/login` | public | `{ email, password }` → tokens. CLINICIAN and ADMIN accounts; email is case-insensitive |
| POST | `/auth/refresh` | public | `{ refreshToken }` → new tokens. Refresh tokens are single-use; reusing an old one revokes all of that user's sessions |
| GET | `/me` | any | the `user` object below |

Tokens response: `{ accessToken, refreshToken, tokenType: "Bearer", expiresIn, user }`.
Access tokens are JWTs valid for 15 minutes (`expiresIn` in seconds); refresh tokens last 30 days.

`user` / `GET /me`: `{ id, role, displayName, preferredLanguage, phone, email, patientId, clinicianId,
linkedPatientIds }`. `patientId` is set for PATIENT, `clinicianId` for CLINICIAN, `linkedPatientIds`
for FAMILY (patients whose alerts they receive); the others are `null` / `[]`.

Login errors are a generic `401 Invalid credentials` (never says whether the phone/email exists).
After 5 failed attempts for the same phone or email within 15 minutes: `429` with `Retry-After`.

**Access rules** (enforced on the server): CLINICIAN → only assigned patients; PATIENT → only
themselves; FAMILY → only alerts of linked patients set to receive alerts; ADMIN → accounts and
assignments only, no clinical data. Wrong role for an endpoint → `403`; another clinician's or
patient's record → `403`; unknown or deleted patient → `404`.

## Patient app
| Method | Path | Who | Purpose |
|---|---|---|---|
| GET | `/me/profile` | PATIENT | profile, medications, schedules, exercise plan, contacts |
| POST | `/me/check-ins` | PATIENT | create check-in (idempotent on client `id`) → `{ checkIn, alerts: [...], riskLevel }` |
| GET | `/me/check-ins` | PATIENT | own history (paginated, newest first) |
| POST | `/me/medication-logs` | PATIENT | log one dose `{ id, medicationScheduleId, scheduledFor, taken, loggedAt }` → `{ log, riskLevel }` |
| POST | `/me/exercise-sessions` | PATIENT | log one session `{ id, exerciseId, startedAt, completed, safetyCheckPassed }` |
| GET | `/me/alerts` | PATIENT, FAMILY | alerts for self / linked patients (paginated, newest first) → items `{ alert, readAt }`; fetching marks them delivered |
| PATCH | `/me/alerts/{id}/read` | PATIENT, FAMILY | mark alert read → `204` (idempotent; `404` if not in this user's inbox) |

**Idempotent creates** (the three POSTs above): `201` for a new record; `200` with the stored record
when the same `id` is sent again (a check-in does not re-run the rules, and returns the alerts it
raised the first time); `409` if the `id` belongs to another patient's record. A dose is also unique
by (`medicationScheduleId`, `scheduledFor`): the first answer wins. Device timestamps may be in the
past (offline) but not more than 5 minutes in the future (`400`). Someone else's schedule, or an
unknown exercise, is `404`.

`alert` object (here and in the clinician endpoints): `{ id, patientId, type, severity, messageKey,
details, status, sourceCheckInId, createdAt, acknowledgedAt, resolvedAt, resolutionNote }`.
Types, severities and `details` per type are listed in docs/data-model.md ("Alert rules").

## Offline sync (mobile)
| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/sync/push` | PATIENT | batch `{ checkIns: [], medicationLogs: [], exerciseSessions: [] }`; each item has client `id`; server upserts idempotently → `{ accepted: [ids], rejected: [{id, reason}], serverTime }` |
| GET | `/sync/pull?since=<ISO>` | PATIENT, FAMILY | changes since timestamp for [sync] tables (incl. soft deletes) → `{ changes: {...}, serverTime }` |

## Clinician dashboard
| Method | Path | Who | Purpose |
|---|---|---|---|
| GET | `/patients?risk=&q=` | CLINICIAN | assigned patients, default sort risk desc then last check-in |
| POST | `/patients` | CLINICIAN | register patient (creates app_user + patient) |
| GET | `/patients/{id}` | CLINICIAN | patient detail + summary stats |
| PUT | `/patients/{id}` | CLINICIAN | update profile |
| GET | `/patients/{id}/check-ins?from=&to=` | CLINICIAN | history (paginated) |
| GET | `/patients/{id}/trends?metric=&days=` | CLINICIAN | time series for charts (pain, breathlessness, fatigue, HR, BP) |
| GET/POST/PUT/DELETE | `/patients/{id}/medications[/{medId}]` | CLINICIAN | manage medications & schedules |
| GET/POST/PUT | `/patients/{id}/exercise-plan` | CLINICIAN | manage exercise plan |
| GET/POST | `/patients/{id}/family-contacts` | CLINICIAN | manage family contacts |
| GET | `/alerts?status=&severity=` | CLINICIAN | alerts across assigned patients |
| PATCH | `/alerts/{id}` | CLINICIAN | `{ status: ACKNOWLEDGED | RESOLVED, note? }` |
| GET/POST | `/patients/{id}/notes` | CLINICIAN | clinical notes |
| GET/POST | `/tasks` , PATCH `/tasks/{id}` | CLINICIAN | follow-up tasks |
| GET | `/dashboard/summary` | CLINICIAN | counts: patients, high risk, check-in rate today, missed today |
| GET/PUT | `/alert-settings` | CLINICIAN | clinic thresholds (Phase 2 UI) |

## Admin
| Method | Path | Who | Purpose |
|---|---|---|---|
| GET/POST | `/admin/clinicians` | ADMIN | manage clinician accounts |
| PATCH | `/admin/patients/{id}/assign` | ADMIN | assign patient to clinician |

## Example: create check-in
```json
POST /api/v1/me/check-ins
{
  "id": "6f1c2b8e-3d0a-4b7e-9f2a-1c5d8e7a9b10",
  "checkedInAt": "2026-12-10T03:15:00Z",
  "pain": 2,
  "breathlessness": "MILD",
  "fatigue": "NONE",
  "heartRate": 76,
  "systolic": 128,
  "diastolic": 82,
  "chestPain": false
}
→ 201
{
  "checkIn": { "...": "..." },
  "alertsRaised": [],
  "riskLevel": "STABLE"
}
```
