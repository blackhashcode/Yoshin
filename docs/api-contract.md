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
| POST | `/me/check-ins` | PATIENT | create check-in (idempotent on client `id`) → `{ checkIn, alertsRaised: [...], riskLevel }` |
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

**Push.** Items use the same shapes as `POST /me/check-ins`, `/me/medication-logs` and
`/me/exercise-sessions` and follow the same rules (idempotent, alert rules run for check-ins,
oldest check-in first). Each item is validated and stored on its own: one bad item never blocks
the others. `accepted` lists every stored id, including ids stored by an earlier push, so the
device can mark them synced. `rejected[].reason` is a readable message such as
`"checkIn: pain must be less than or equal to 10"`; resend only when it says to retry. Lists may
be omitted; more than 500 items in one list is a `400`. Alerts raised by pushed check-ins arrive
with the next pull.

**Pull.** `changes` has one list per synced table: `patients`, `medications`,
`medicationSchedules`, `medicationLogs`, `checkIns`, `exercisePlans` (with the exercise's titles,
video and safety questions), `exerciseSessions` and `alerts` (with `patientName` and this user's
`readAt`). Every item has `updatedAt` and `deletedAt`; upsert by `id` and remove items with
`deletedAt` set. Send `serverTime` back as the next `since`.
- Without `since` (first sync): current profile, medications and plan, plus 90 days of history;
  deleted rows are left out.
- With `since`: rows changed after `since − 60 s`. The overlap catches transactions that committed
  late; repeats are harmless because the device upserts.
- FAMILY users receive only `alerts`, for linked patients with `receivesAlerts`.
- Schedule times are local `HH:mm` strings in the patient's timezone.

## Clinician dashboard
All endpoints are CLINICIAN only and limited to the clinician's assigned patients: another
clinician's patient is `403`, an unknown one `404`. Lists are paginated (`page`, `size`, `sort`).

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
| GET | `/exercises` | CLINICIAN | exercise catalogue to pick plan items from |
| GET/POST | `/patients/{id}/family-contacts` | CLINICIAN | manage family contacts |
| GET | `/alerts?status=&severity=&patientId=` | CLINICIAN | alerts across assigned patients |
| PATCH | `/alerts/{id}` | CLINICIAN | `{ status: ACKNOWLEDGED | RESOLVED, note? }` |
| GET/POST | `/patients/{id}/notes` | CLINICIAN | clinical notes |
| GET/POST | `/tasks?status=&patientId=` , PATCH `/tasks/{id}` | CLINICIAN | follow-up tasks |
| GET | `/dashboard/summary` | CLINICIAN | counts: patients, high risk, check-in rate today, missed today |
| GET/PUT | `/alert-settings` | CLINICIAN | clinic thresholds (Phase 2 UI; **not implemented yet**) |

Details:
- **Patient list** — items `{ id, displayName, phone, riskLevel, surgeryType, surgeryDate,
  dischargeDate, lastCheckInAt, openAlerts }`. Default order: risk (HIGH first), then longest since
  the last check-in (never checked in first). `sort` keys: `risk`, `lastCheckInAt`, `name`,
  `surgeryDate`, `dischargeDate`; others are `400`. `q` matches name, phone or the start of the id.
- **Register** — `{ displayName, phone, preferredLanguage?, dateOfBirth?, sex?, surgeryType?,
  surgeryDate?, dischargeDate?, emergencyPhone?, timezone? }` → `201 { patient, initialPin }`. The
  server generates a random 6-digit PIN, stores only its hash and returns it **once**; the clinician
  hands it to the patient. The patient is assigned to the registering clinician. Phone already used:
  `409`.
- **Detail** — profile plus `stats` over the last 7 days: `lastCheckInAt`, `checkInsLast7Days`,
  `dosesDue`, `dosesTaken`, `medicationAdherence` (taken / due, `null` when nothing was due),
  `exerciseSessionsCompleted`, `exerciseSessionsPlanned` (sum of weekly frequencies) and
  `openAlerts` by severity. `PUT` replaces every profile field.
- **Trends** — `metric` is one of `PAIN`, `BREATHLESSNESS`, `FATIGUE`, `HEART_RATE`, `BLOOD_PRESSURE`
  (omit for all); `days` 1–365 (default 30) → `{ metric, days, points: [{ at, values }] }`, one point
  per check-in, oldest first. Breathlessness and fatigue are 0 = NONE, 1 = MILD, 2 = SEVERE.
- **Medications** — body `{ name, dose, instructions?, active?, schedules: [{ id?, timeOfDay: "HH:mm",
  daysOfWeek: [...] }] }`. On `PUT`, schedules sent with their `id` are kept (their dose history stays
  linked) and schedules not sent are removed. `DELETE` is a soft delete (the app drops it at the next
  sync).
- **Exercise plan** — `POST { exerciseId, frequencyPerWeek }` adds one exercise (`409` if already in
  the plan); `PUT { items: [...] }` replaces the whole plan (exercises not listed are removed).
- **Family contacts** — `POST { name, phone, relationship?, receivesAlerts?, createLogin? }` →
  `201 { contact, initialPin }`. With `createLogin: true` the contact gets a FAMILY login with a
  random 6-digit PIN returned **once**, or is linked to the existing FAMILY account with that phone
  (then `initialPin` is `null`). A phone belonging to a non-family account, or a second contact
  with the same phone for the patient, is `409`.
- **Alerts** — items `{ alert, patientName }`. `PATCH` acknowledges (OPEN → ACKNOWLEDGED) or
  resolves (OPEN or ACKNOWLEDGED → RESOLVED); other transitions are `409`. The patient's risk level
  is recalculated; only OPEN alerts count, so acknowledging lowers it.
- **Tasks** — the clinician's own tasks only (someone else's task is `404`), earliest due first.
  `POST { patientId, title, dueDate }`; `PATCH { title?, dueDate?, status? }` (DONE sets
  `completedAt`, OPEN clears it). Items include `patientName` and `overdue` (OPEN and due before
  today, UTC).
- **Dashboard summary** — `{ patients, byRisk, checkedInToday, checkInRateToday, missedToday,
  openAlerts, openTasks, overdueTasks }`. "Today" is each patient's own calendar day in their
  timezone; `missedToday` = patients with no check-in yet today.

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
