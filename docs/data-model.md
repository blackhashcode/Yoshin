# Yoshin — Data Model

All tables: `id UUID PK`, `created_at`, `updated_at` (timestamptz).
Tables synced to mobile also have `deleted_at` (soft delete) and are marked **[sync]**.

## Accounts
**app_user** — `phone` (unique, nullable for clinicians), `email` (unique, nullable for patients),
`password_hash`, `role` (PATIENT | FAMILY | CLINICIAN | ADMIN), `display_name`,
`preferred_language` (EN | BN | JA), `active`.

**refresh_token** — `user_id → app_user`, `token_hash` (SHA-256, unique), `expires_at`,
`revoked_at` (nullable). Rotated on every `/auth/refresh`; revoked tokens are rejected.

**clinic** — `name`, `address`.

**clinician** — `user_id → app_user`, `clinic_id → clinic`, `specialty`.

## Patients
**patient** [sync] — `user_id → app_user`, `clinic_id → clinic`,
`assigned_clinician_id → clinician`, `date_of_birth`, `sex`, `surgery_type`, `surgery_date`,
`discharge_date`, `risk_level` (HIGH | WATCH | STABLE, derived), `emergency_phone`,
`timezone` (IANA zone id, default `Asia/Dhaka`; used for medication schedules and missed-check-in rules).

**family_contact** — `patient_id → patient`, `user_id → app_user` (FAMILY role, nullable until
they register), `name`, `phone`, `relationship`, `receives_alerts` (bool).

## Medication
**medication** [sync] — `patient_id`, `name`, `dose`, `instructions`, `active`.

**medication_schedule** [sync] — `medication_id`, `time_of_day` (local time in `patient.timezone`),
`days_of_week` (smallint bitmask: bit 0 = Monday … bit 6 = Sunday; 127 = every day).

**medication_log** [sync] — `patient_id`, `medication_schedule_id`, `scheduled_for` (timestamptz),
`taken` (bool), `logged_at`. Created on device; unique (`medication_schedule_id`, `scheduled_for`).

## Check-ins
**check_in** [sync, append-only] — `patient_id`, `checked_in_at`, `pain` (0–10),
`breathlessness` (NONE | MILD | SEVERE), `fatigue` (NONE | MILD | SEVERE),
`heart_rate` (nullable), `systolic` (nullable), `diastolic` (nullable),
`chest_pain` (bool), `emergency_flag` (bool; set by the server = `chest_pain` OR `breathlessness = SEVERE`), `notes` (nullable; the app writes `not asked: emergency` when an emergency answer ended the check-in early), `source` (APP | CLINICIAN).
Index: (`patient_id`, `checked_in_at` desc).

## Exercise
**exercise** — `title_en`, `title_bn`, `title_ja`, `video_url`, `duration_minutes`,
`safety_questions` (jsonb).

**exercise_plan** [sync] — `patient_id`, `exercise_id`, `frequency_per_week`, `active`.

**exercise_session** [sync] — `patient_id`, `exercise_id`, `started_at`, `completed` (bool),
`safety_check_passed` (bool).

## Alerts
**alert_setting** — `clinic_id`, `patient_id` (nullable = clinic default), `key`, `value`.
Keys: `missedCheckinHours`, `missedDosesInRow`, `worseningDays`, `systolicMax`,
`systolicMin`, `heartRateMax`, `heartRateMin`. Seed values are **placeholders** to be confirmed
by a clinician before any pilot:

| Key | Placeholder |
|---|---|
| missedCheckinHours | 36 |
| missedDosesInRow | 2 |
| worseningDays | 3 |
| systolicMin / systolicMax | 90 / 160 |
| heartRateMin / heartRateMax | 50 / 120 |

**alert** [sync] — `patient_id`, `type` (MISSED_CHECKIN | MISSED_MEDICATION | WORSENING_TREND |
VITAL_OUT_OF_RANGE | EMERGENCY_ANSWER), `severity` (HIGH | WATCH), `message_key`
(i18n key), `details` (jsonb), `status` (OPEN | ACKNOWLEDGED | RESOLVED),
`acknowledged_by → clinician`, `acknowledged_at`, `resolved_by → clinician`, `resolved_at`,
`resolution_note` (nullable), `source_check_in_id` (nullable).
Index: (`patient_id`, `status`), (`severity`, `created_at`).

**alert_recipient** — `alert_id`, `user_id`, `channel` (IN_APP | PUSH | SMS),
`delivered_at`, `read_at`.

### Alert rules
The rule engine (`alert` module) runs on each check-in, on each logged dose, and every 15 minutes.
A threshold that is not configured switches its rule off (there are no built-in fallbacks).

| type | severity | message_key | When | Repeats while an alert is OPEN/ACKNOWLEDGED? |
|---|---|---|---|---|
| EMERGENCY_ANSWER | HIGH | `alert.emergencyAnswer` | check-in has `emergency_flag` | yes, every check-in |
| VITAL_OUT_OF_RANGE | WATCH | `alert.vitalOutOfRange` | heart rate or systolic outside min/max (limits are inside the range) | yes, every check-in |
| WORSENING_TREND | WATCH | `alert.worseningTrend` | pain, breathlessness or fatigue strictly worse each day for `worseningDays` days in a row (needs `worseningDays` + 1 daily check-ins; the latest check-in of each local day counts; a missing day breaks the streak) | no |
| MISSED_CHECKIN | WATCH | `alert.missedCheckin` | no check-in for `missedCheckinHours` (measured from registration if the patient never checked in) | no |
| MISSED_MEDICATION | WATCH | `alert.missedMedication` | the latest `missedDosesInRow` due doses, across all medications, were missed. A dose with no log counts as missed 2 h after its time (`yoshin.alerts.dose-grace`) | no |

`details` (jsonb) per type: EMERGENCY_ANSWER `{chestPain, breathlessness, pain}`;
VITAL_OUT_OF_RANGE `{violations: [{vital, value, direction: ABOVE|BELOW, limit}]}`;
WORSENING_TREND `{days, symptoms: [...], from, to}`; MISSED_CHECKIN `{lastCheckInAt, hoursSince,
thresholdHours}`; MISSED_MEDICATION `{missedInRow, threshold, lastMissedAt}`. Clients build the
translated message from `message_key` + `details`.

Recipients (one IN_APP row each): the patient, the assigned clinician, and family contacts with a
linked account and `receives_alerts`.

## Clinician work
**clinical_note** — `patient_id`, `clinician_id`, `body`.

**follow_up_task** — `patient_id`, `clinician_id`, `title`, `due_date`,
`status` (OPEN | DONE), `completed_at`.

## Relationships (summary)
```
clinic 1─* clinician 1─* patient 1─* check_in
                          patient 1─* medication 1─* medication_schedule 1─* medication_log
                          patient 1─* exercise_plan, exercise_session
                          patient 1─* alert 1─* alert_recipient
                          patient 1─* family_contact
                          patient 1─* clinical_note, follow_up_task
```

## Risk level derivation
- Any OPEN alert with severity HIGH → `HIGH`
- Else any OPEN alert with severity WATCH → `WATCH`
- Else → `STABLE`
Recalculated whenever an alert is created, acknowledged or resolved.
