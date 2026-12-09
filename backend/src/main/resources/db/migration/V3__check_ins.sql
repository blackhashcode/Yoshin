-- Daily check-ins. Append-only; deleted_at exists only for the sync protocol.

CREATE TABLE check_in (
    id             UUID         PRIMARY KEY,
    patient_id     UUID         NOT NULL REFERENCES patient (id),
    checked_in_at  TIMESTAMPTZ  NOT NULL,
    pain           SMALLINT     NOT NULL CHECK (pain BETWEEN 0 AND 10),
    breathlessness VARCHAR(8)   NOT NULL CHECK (breathlessness IN ('NONE', 'MILD', 'SEVERE')),
    fatigue        VARCHAR(8)   NOT NULL CHECK (fatigue IN ('NONE', 'MILD', 'SEVERE')),
    -- plausibility bounds only; clinical ranges live in alert_setting
    heart_rate     SMALLINT     CHECK (heart_rate BETWEEN 20 AND 250),
    systolic       SMALLINT     CHECK (systolic BETWEEN 50 AND 300),
    diastolic      SMALLINT     CHECK (diastolic BETWEEN 20 AND 200),
    chest_pain     BOOLEAN      NOT NULL DEFAULT FALSE,
    emergency_flag BOOLEAN      NOT NULL DEFAULT FALSE,
    notes          VARCHAR(1000),
    source         VARCHAR(10)  NOT NULL DEFAULT 'APP' CHECK (source IN ('APP', 'CLINICIAN')),
    created_at     TIMESTAMPTZ  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL,
    deleted_at     TIMESTAMPTZ
);
CREATE INDEX idx_check_in_patient_time ON check_in (patient_id, checked_in_at DESC);
CREATE INDEX idx_check_in_updated ON check_in (patient_id, updated_at);
