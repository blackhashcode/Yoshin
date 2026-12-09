-- ============================================================================
-- SAMPLE DATA ONLY - never real patient data. Loaded only with the `local` profile.
-- All names and phone numbers are fictional.
--
-- Sample logins (test values for local development):
--   Admin:       admin@yoshin.local       / yoshin-demo
--   Clinicians:  dr.rahman@yoshin.local   / yoshin-demo   (patients 1-6)
--                dr.sato@yoshin.local     / yoshin-demo   (patients 7-12)
--   Patients:    +8801700000001 ... +8801700000012 / PIN 1234
--   Family:      +8801710000001 (patient 1), +8801710000011 (patient 11) / PIN 1234
--
-- Patient profiles (14 days of check-ins):
--   stable        1, 2, 6, 7, 8
--   worsening     3, 9    pain/fatigue rising over the last 4 days
--   missed        4, 10   no check-ins or dose logs for the last 3 days
--   vitals_high   5       systolic 168-172 and HR 104 on the last 2 days
--   emergency     11      chest pain + severe breathlessness yesterday
--   nonadherent   12      all doses missed for the last 4 days
--
-- Idempotent: fixed IDs derived from names + ON CONFLICT DO NOTHING. Flyway reruns this file
-- whenever it changes; existing rows are kept and missing days are added.
-- Risk levels stay STABLE and no alerts are seeded: the rule engine derives them.
-- ============================================================================

-- Deterministic UUID from a label, so reruns hit the same rows.
CREATE OR REPLACE FUNCTION pg_temp.sid(label TEXT) RETURNS UUID
    LANGUAGE sql IMMUTABLE AS $$ SELECT md5('yoshin-seed:' || label)::uuid $$;

-- BCrypt (cost 10) of 'yoshin-demo' and '1234'.
CREATE TEMP TABLE seed_secret (name TEXT PRIMARY KEY, hash TEXT NOT NULL) ON COMMIT DROP;
INSERT INTO seed_secret VALUES
    ('password', '$2a$10$.BAMobFJkKZDakEFcVFE/.PNuzeLnHLfb7YSX7P8uasY6JE17R9xS'),
    ('pin',      '$2a$10$TPDS/8fanvJbUibmP2ga8uaT8o0P1YDooRQ3UPwwEIDeg1nwWC2ey');

-- ---------------------------------------------------------------------------
-- Clinic, admin, clinicians
-- ---------------------------------------------------------------------------
INSERT INTO clinic (id, name, address, created_at, updated_at)
VALUES (pg_temp.sid('clinic'), 'Yoshin Demo Cardiac Rehab Clinic', 'Sample Road 1, Dhaka (fictional)', now(), now())
ON CONFLICT DO NOTHING;

INSERT INTO app_user (id, phone, email, password_hash, role, display_name, preferred_language, active, created_at, updated_at)
SELECT pg_temp.sid('user:' || u.label), NULL, u.email, s.hash, u.role, u.display_name, u.lang, TRUE, now(), now()
FROM (VALUES
        ('admin',     'admin@yoshin.local',     'ADMIN',     'Demo Admin',       'EN'),
        ('clinician1','dr.rahman@yoshin.local', 'CLINICIAN', 'Dr. Amina Rahman', 'BN'),
        ('clinician2','dr.sato@yoshin.local',   'CLINICIAN', 'Dr. Kenji Sato',   'EN')
     ) AS u(label, email, role, display_name, lang)
CROSS JOIN seed_secret s WHERE s.name = 'password'
ON CONFLICT DO NOTHING;

INSERT INTO clinician (id, user_id, clinic_id, specialty, created_at, updated_at)
VALUES
    (pg_temp.sid('clinician1'), pg_temp.sid('user:clinician1'), pg_temp.sid('clinic'), 'Cardiac rehabilitation', now(), now()),
    (pg_temp.sid('clinician2'), pg_temp.sid('user:clinician2'), pg_temp.sid('clinic'), 'Cardiology',             now(), now())
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------------
-- Patients
-- ---------------------------------------------------------------------------
CREATE TEMP TABLE seed_patient (
    n INT PRIMARY KEY, name TEXT, sex TEXT, dob DATE, lang TEXT, surgery TEXT, surgery_days_ago INT, profile TEXT
) ON COMMIT DROP;
INSERT INTO seed_patient VALUES
    ( 1, 'Rahim Uddin',     'MALE',   DATE '1958-03-14', 'BN', 'CABG',                 40, 'stable'),
    ( 2, 'Fatema Begum',    'FEMALE', DATE '1962-07-02', 'BN', 'PCI with stent',       25, 'stable'),
    ( 3, 'Karim Hossain',   'MALE',   DATE '1955-11-21', 'BN', 'CABG',                 30, 'worsening'),
    ( 4, 'Nasrin Akter',    'FEMALE', DATE '1966-01-09', 'BN', 'Valve replacement',    35, 'missed'),
    ( 5, 'Jamal Ahmed',     'MALE',   DATE '1960-05-30', 'EN', 'PCI with stent',       20, 'vitals_high'),
    ( 6, 'Shirin Sultana',  'FEMALE', DATE '1970-09-17', 'BN', 'PCI with stent',       45, 'stable'),
    ( 7, 'Hiroshi Tanaka',  'MALE',   DATE '1952-12-05', 'JA', 'CABG',                 50, 'stable'),
    ( 8, 'Yuki Nakamura',   'FEMALE', DATE '1963-04-11', 'JA', 'Valve repair',         28, 'stable'),
    ( 9, 'Abdul Malek',     'MALE',   DATE '1957-08-23', 'BN', 'CABG',                 22, 'worsening'),
    (10, 'Rokeya Khatun',   'FEMALE', DATE '1961-02-27', 'BN', 'PCI with stent',       33, 'missed'),
    (11, 'Tanvir Islam',    'MALE',   DATE '1968-06-19', 'EN', 'CABG',                 18, 'emergency'),
    (12, 'Salma Chowdhury', 'FEMALE', DATE '1959-10-03', 'BN', 'Valve replacement',    38, 'nonadherent');

INSERT INTO app_user (id, phone, email, password_hash, role, display_name, preferred_language, active, created_at, updated_at)
SELECT pg_temp.sid('user:patient' || p.n), '+88017000000' || lpad(p.n::text, 2, '0'), NULL, s.hash,
       'PATIENT', p.name, p.lang, TRUE, now(), now()
FROM seed_patient p CROSS JOIN seed_secret s WHERE s.name = 'pin'
ON CONFLICT DO NOTHING;

INSERT INTO patient (id, user_id, clinic_id, assigned_clinician_id, date_of_birth, sex, surgery_type,
                     surgery_date, discharge_date, risk_level, emergency_phone, timezone, created_at, updated_at)
SELECT pg_temp.sid('patient' || p.n), pg_temp.sid('user:patient' || p.n), pg_temp.sid('clinic'),
       pg_temp.sid(CASE WHEN p.n <= 6 THEN 'clinician1' ELSE 'clinician2' END),
       p.dob, p.sex, p.surgery,
       current_date - p.surgery_days_ago, current_date - p.surgery_days_ago + 7,
       'STABLE', '999', 'Asia/Dhaka', now(), now()
FROM seed_patient p
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------------
-- Family contacts (patients 1 and 11 have registered FAMILY accounts)
-- ---------------------------------------------------------------------------
INSERT INTO app_user (id, phone, email, password_hash, role, display_name, preferred_language, active, created_at, updated_at)
SELECT pg_temp.sid('user:family' || f.n), '+88017100000' || lpad(f.n::text, 2, '0'), NULL, s.hash,
       'FAMILY', f.name, 'BN', TRUE, now(), now()
FROM (VALUES (1, 'Sumi Uddin'), (11, 'Nadia Islam')) AS f(n, name)
CROSS JOIN seed_secret s WHERE s.name = 'pin'
ON CONFLICT DO NOTHING;

INSERT INTO family_contact (id, patient_id, user_id, name, phone, relationship, receives_alerts, created_at, updated_at)
SELECT pg_temp.sid('family' || p.n), pg_temp.sid('patient' || p.n),
       CASE WHEN p.n IN (1, 11) THEN pg_temp.sid('user:family' || p.n) END,
       CASE p.n WHEN 1 THEN 'Sumi Uddin' WHEN 11 THEN 'Nadia Islam' ELSE 'Family of ' || p.name END,
       '+88017100000' || lpad(p.n::text, 2, '0'),
       CASE WHEN p.n % 2 = 0 THEN 'Daughter' ELSE 'Spouse' END,
       TRUE, now(), now()
FROM seed_patient p
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------------
-- Medications and schedules (times are in the patient's timezone, Asia/Dhaka)
-- ---------------------------------------------------------------------------
CREATE TEMP TABLE seed_med (code TEXT PRIMARY KEY, name TEXT, dose TEXT, instructions TEXT) ON COMMIT DROP;
INSERT INTO seed_med VALUES
    ('aspirin',      'Aspirin',      '75 mg', 'After breakfast'),
    ('atorvastatin', 'Atorvastatin', '20 mg', 'At night'),
    ('metoprolol',   'Metoprolol',   '25 mg', 'Morning and evening, with food');

CREATE TEMP TABLE seed_schedule (code TEXT PRIMARY KEY, med TEXT, time_of_day TIME) ON COMMIT DROP;
INSERT INTO seed_schedule VALUES
    ('aspirin-am',    'aspirin',      TIME '08:00'),
    ('atorva-pm',     'atorvastatin', TIME '21:00'),
    ('metoprolol-am', 'metoprolol',   TIME '08:00'),
    ('metoprolol-pm', 'metoprolol',   TIME '20:00');

INSERT INTO medication (id, patient_id, name, dose, instructions, active, created_at, updated_at)
SELECT pg_temp.sid('med:' || p.n || ':' || m.code), pg_temp.sid('patient' || p.n),
       m.name, m.dose, m.instructions, TRUE, now(), now()
FROM seed_patient p CROSS JOIN seed_med m
ON CONFLICT DO NOTHING;

INSERT INTO medication_schedule (id, medication_id, time_of_day, days_of_week, created_at, updated_at)
SELECT pg_temp.sid('sched:' || p.n || ':' || s.code), pg_temp.sid('med:' || p.n || ':' || s.med),
       s.time_of_day, 127, now(), now()
FROM seed_patient p CROSS JOIN seed_schedule s
ON CONFLICT DO NOTHING;

-- Dose logs for the last 14 days (only doses whose time has passed).
INSERT INTO medication_log (id, patient_id, medication_schedule_id, scheduled_for, taken, logged_at, created_at, updated_at)
SELECT pg_temp.sid('medlog:' || p.n || ':' || s.code || ':' || day),
       pg_temp.sid('patient' || p.n), pg_temp.sid('sched:' || p.n || ':' || s.code),
       slot, taken, slot + INTERVAL '20 minutes', now(), now()
FROM seed_patient p
CROSS JOIN seed_schedule s
CROSS JOIN generate_series(0, 13) AS d
CROSS JOIN LATERAL (SELECT current_date - d AS day) dd
CROSS JOIN LATERAL (SELECT (dd.day + s.time_of_day) AT TIME ZONE 'Asia/Dhaka' AS slot) sl
CROSS JOIN LATERAL (SELECT CASE
        WHEN p.profile = 'nonadherent' AND d <= 3 THEN FALSE
        WHEN p.profile = 'worsening' AND d % 5 = 0 THEN FALSE
        ELSE TRUE END AS taken) t
WHERE slot + INTERVAL '20 minutes' <= now()
  AND NOT (p.profile = 'missed' AND d <= 2)
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------------
-- Check-ins: one per day at 09:00 local time for the last 14 days
-- ---------------------------------------------------------------------------
INSERT INTO check_in (id, patient_id, checked_in_at, pain, breathlessness, fatigue, heart_rate, systolic, diastolic,
                      chest_pain, emergency_flag, notes, source, created_at, updated_at)
SELECT pg_temp.sid('checkin:' || p.n || ':' || day), pg_temp.sid('patient' || p.n), ts,
       v.pain, v.breathlessness, v.fatigue, v.heart_rate, v.systolic, v.diastolic,
       v.chest_pain, v.chest_pain OR v.breathlessness = 'SEVERE', NULL, 'APP', now(), now()
FROM seed_patient p
CROSS JOIN generate_series(0, 13) AS d
CROSS JOIN LATERAL (SELECT current_date - d AS day, 13 - d AS i) dd
CROSS JOIN LATERAL (SELECT (dd.day + TIME '09:00') AT TIME ZONE 'Asia/Dhaka' AS ts) t
CROSS JOIN LATERAL (
    SELECT
        CASE
            WHEN p.profile = 'worsening' AND i >= 10 THEN 3 + (i - 10) * 2       -- 3, 5, 7, 9
            WHEN p.profile = 'emergency' AND d = 1 THEN 8
            ELSE 1 + (p.n + i) % 2
        END AS pain,
        CASE
            WHEN p.profile = 'emergency' AND d = 1 THEN 'SEVERE'
            WHEN p.profile = 'worsening' AND i >= 10 THEN 'MILD'
            WHEN (p.n + i) % 5 = 0 THEN 'MILD'
            ELSE 'NONE'
        END AS breathlessness,
        CASE
            WHEN p.profile = 'worsening' AND i >= 12 THEN 'SEVERE'
            WHEN p.profile = 'worsening' AND i >= 10 THEN 'MILD'
            WHEN (p.n + i) % 4 = 0 THEN 'MILD'
            ELSE 'NONE'
        END AS fatigue,
        CASE
            WHEN p.profile = 'vitals_high' AND d <= 1 THEN 104
            WHEN p.profile = 'worsening' AND i >= 10 THEN 84 + (i - 10) * 4
            WHEN p.profile = 'emergency' AND d = 1 THEN 118
            ELSE 66 + (p.n * 3 + i) % 10
        END AS heart_rate,
        CASE
            WHEN p.profile = 'vitals_high' AND d <= 1 THEN 172 - d * 4           -- 168, 172
            ELSE 116 + (p.n + i * 7) % 14
        END AS systolic,
        CASE
            WHEN p.profile = 'vitals_high' AND d <= 1 THEN 98
            ELSE 74 + (p.n + i) % 8
        END AS diastolic,
        (p.profile = 'emergency' AND d = 1) AS chest_pain
) v
WHERE ts <= now()
  AND NOT (p.profile = 'missed' AND d <= 2)
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------------
-- Exercise catalogue, plans and a few sessions (videos come later: video_url NULL)
-- ---------------------------------------------------------------------------
INSERT INTO exercise (id, title_en, title_bn, title_ja, video_url, duration_minutes, safety_questions, created_at, updated_at)
VALUES
    (pg_temp.sid('exercise:walking'),   'Gentle walking',      'হালকা হাঁটা',          '軽いウォーキング', NULL, 15,
     '[{"key":"exercise.safety.chestPain"},{"key":"exercise.safety.dizziness"},{"key":"exercise.safety.breathless"}]', now(), now()),
    (pg_temp.sid('exercise:marching'),  'Seated marching',     'বসে মার্চিং',           '座ったまま足踏み', NULL, 10,
     '[{"key":"exercise.safety.chestPain"},{"key":"exercise.safety.dizziness"}]', now(), now()),
    (pg_temp.sid('exercise:breathing'), 'Breathing exercises', 'শ্বাস-প্রশ্বাসের ব্যায়াম', '呼吸法',           NULL, 5,
     '[{"key":"exercise.safety.chestPain"}]', now(), now())
ON CONFLICT DO NOTHING;

INSERT INTO exercise_plan (id, patient_id, exercise_id, frequency_per_week, active, created_at, updated_at)
SELECT pg_temp.sid('plan:' || p.n || ':' || e.code), pg_temp.sid('patient' || p.n),
       pg_temp.sid('exercise:' || e.code), e.freq, TRUE, now(), now()
FROM seed_patient p
CROSS JOIN (VALUES ('walking', 5), ('breathing', 7)) AS e(code, freq)
ON CONFLICT DO NOTHING;

INSERT INTO exercise_session (id, patient_id, exercise_id, started_at, completed, safety_check_passed, created_at, updated_at)
SELECT pg_temp.sid('session:' || p.n || ':' || day), pg_temp.sid('patient' || p.n), pg_temp.sid('exercise:walking'),
       (day + TIME '17:00') AT TIME ZONE 'Asia/Dhaka', TRUE, TRUE, now(), now()
FROM seed_patient p
CROSS JOIN (VALUES (1), (2), (4), (6)) AS d(days_ago)
CROSS JOIN LATERAL (SELECT current_date - d.days_ago AS day) dd
WHERE p.profile = 'stable'
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------------
-- Alert thresholds: clinic defaults.
-- PLACEHOLDER VALUES - must be confirmed by a clinician before any pilot.
-- ---------------------------------------------------------------------------
INSERT INTO alert_setting (id, clinic_id, patient_id, key, value, created_at, updated_at)
SELECT pg_temp.sid('setting:' || k.key), pg_temp.sid('clinic'), NULL, k.key, k.value, now(), now()
FROM (VALUES
        ('missedCheckinHours', 36),   -- PLACEHOLDER
        ('missedDosesInRow',    2),   -- PLACEHOLDER
        ('worseningDays',       3),   -- PLACEHOLDER
        ('systolicMax',       160),   -- PLACEHOLDER
        ('systolicMin',        90),   -- PLACEHOLDER
        ('heartRateMax',      120),   -- PLACEHOLDER
        ('heartRateMin',       50)    -- PLACEHOLDER
     ) AS k(key, value)
ON CONFLICT DO NOTHING;
