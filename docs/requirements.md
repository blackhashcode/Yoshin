# Yoshin — Requirements (Prototype)

## Goal
Keep cardiac patients connected to rehabilitation after hospital discharge through a simple,
low-cost, offline-capable app, and help clinicians see who needs attention first.

## User roles
| Role | Uses | Can do |
|---|---|---|
| Patient | Android app | Daily check-in, exercises, view own history, receive alerts |
| Family member | Android app (family mode) | Receive alerts for the linked patient only |
| Clinician | Web dashboard | Manage assigned patients, view check-ins/alerts, notes, tasks, thresholds |
| Admin | Web dashboard | Manage clinician accounts, assign patients |

## Functional requirements

### Patient app
- **FR-1 Login & profile** — Login with phone number + PIN (OTP via SMS later). Profile shows
  surgery date, medications, exercise plan, emergency contacts (set up by clinician).
- **FR-2 Daily check-in** — Pain (0–10), breathlessness (none/mild/severe), fatigue
  (none/mild/severe), medication taken (yes/no per scheduled dose), heart rate and blood
  pressure entered manually. One question per screen. Completes in about 1 minute.
- **FR-3 Language & voice** — English, Bangla, Japanese; switchable anytime. Voice prompt per question.
- **FR-4 Exercise module** — Guided videos, safety questions before each session, completion tracking.
- **FR-5 Offline mode** — Every patient feature works without internet; data syncs later.
  Sync state visible to the user.
- **FR-6 Reminders** — Daily check-in reminder; medication reminders at scheduled times.
- **FR-7 Emergency screen** — Emergency answers (e.g. chest pain) open an immediate
  "call emergency now" screen with one-tap calling. Works offline.
  - Check-in order: pain → breathlessness → fatigue → chest pain → heart rate (optional) →
    blood pressure (optional) → review. Severe breathlessness or chest pain = yes saves the
    check-in at once and opens the emergency screen. Questions not yet asked get their mildest
    value and the note `not asked: emergency`; the server raises the HIGH alert on the next sync.
  - The app opens the phone's dialer with the number filled in (national emergency number,
    plus the patient's `emergency_phone` when it differs). Android does not let apps place
    emergency calls directly. The screen is also reachable from the sign-in screen.

### Alerts (backend)
- **FR-8 Rule engine** — Evaluates rules on each check-in and on a schedule:
  - missed check-in (no check-in for `missedCheckinHours`)
  - missed medication (`missedDosesInRow` consecutive missed doses)
  - worsening symptom trend (symptom worse for `worseningDays` consecutive days)
  - vital sign outside clinician-set range (`systolicMax`, `systolicMin`, `heartRateMax`, `heartRateMin`)
  - emergency answer in a check-in (always HIGH)
  All thresholds come from `alert_setting`. Default values are `TBD` until confirmed by a clinician.
- **FR-9 Alert delivery** — Each alert is delivered to the patient, the assigned clinician and
  linked family members. Prototype: in-app via sync/polling. Later: push (FCM) and SMS.
- **FR-9a Risk level** — Each patient has a current risk level (HIGH / WATCH / STABLE)
  derived from open alerts.

### Clinician dashboard
- **FR-10 Patient list** — Sorted by risk; search by name/ID; filter by risk level.
- **FR-11 Patient detail** — Check-in history, trend charts, medication adherence, exercise completion, alerts.
- **FR-12 Notes & tasks** — Add notes; create follow-up tasks with due date; mark done.
- **FR-13 Patient management** — Register patient, set medications and exercise plan, link family contacts.
- **FR-14 Alert settings** — View/adjust thresholds per clinic (and optionally per patient).
- **FR-15 Acknowledge alerts** — Clinician acknowledges/resolves an alert with an optional note.

## Non-functional requirements
- **NFR-1 Low-end devices** — Android 8.0+, 2 GB RAM; app size kept small.
- **NFR-2 Usability** — Usable by people with low literacy: large buttons, icons + words, voice.
- **NFR-3 Offline-first** — No data loss when offline; idempotent sync.
- **NFR-4 Security & privacy** — JWT auth, role-based access on the server, passwords/PINs
  hashed (BCrypt), secrets in env vars. Prototype uses sample data only.
- **NFR-5 Performance** — Patient list loads under 2 s for 500 patients on local hosting.
- **NFR-6 Scalability** — Stateless API, pagination, indexed queries, modular monolith that
  can be containerised and split later.
- **NFR-7 Maintainability** — Tests for every feature, OpenAPI docs, CI on every PR.
- **NFR-8 i18n** — All user-facing text translatable (EN / BN / JA).

## Prototype scope
| Phase 1 (build now) | Later |
|---|---|
| FR-1, FR-2, FR-5, FR-7 | FR-4 exercise videos |
| FR-8, FR-9 (in-app), FR-9a | Push (FCM) and SMS delivery |
| FR-10, FR-11, FR-12, FR-15 | FR-14 settings screen (seeded defaults for now) |
| English + Bangla | Japanese, voice prompts |
| Local hosting (Docker PostgreSQL) | Cloud deployment |

## Definition of done (per feature)
Code + tests passing + API documented in Swagger + `docs/` updated + PR reviewed by one teammate.
