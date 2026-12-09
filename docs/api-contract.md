# Yoshin — API Contract (v1)

Base URL: `/api/v1`. JSON only. Auth: `Authorization: Bearer <JWT>` except `/auth/*`.
Errors: RFC 9457 problem details `{ type, title, status, detail, instance, errors? }`.
Lists: `?page=0&size=20&sort=field,desc` → `{ content: [...], page, size, totalElements, totalPages }`.
Timestamps: ISO-8601 UTC. IDs: UUID (mobile may generate them for offline records).
The live, authoritative spec is Swagger UI: `http://localhost:8080/swagger-ui.html`.

## Auth
| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/auth/patient/login` | public | `{ phone, pin }` → `{ accessToken, refreshToken, user }`. Used by PATIENT and FAMILY accounts; the role in `user` decides access |
| POST | `/auth/staff/login` | public | `{ email, password }` → tokens |
| POST | `/auth/refresh` | public | `{ refreshToken }` → new tokens (refresh token is rotated; the old one is revoked) |
| GET | `/me` | any | current user + role + linked patient (if any) |

## Patient app
| Method | Path | Who | Purpose |
|---|---|---|---|
| GET | `/me/profile` | PATIENT | profile, medications, schedules, exercise plan, contacts |
| POST | `/me/check-ins` | PATIENT | create check-in (idempotent on client `id`) → returns created check-in + any alerts raised |
| GET | `/me/check-ins` | PATIENT | own history (paginated) |
| POST | `/me/medication-logs` | PATIENT | log taken/missed doses (idempotent) |
| POST | `/me/exercise-sessions` | PATIENT | log exercise session (idempotent) |
| GET | `/me/alerts` | PATIENT, FAMILY | alerts for self / linked patient |
| PATCH | `/me/alerts/{id}/read` | PATIENT, FAMILY | mark alert read |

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
