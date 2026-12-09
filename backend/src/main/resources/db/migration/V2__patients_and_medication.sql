-- Patients, family contacts and medication. [sync] tables carry deleted_at.

CREATE TABLE patient (
    id                    UUID         PRIMARY KEY,
    user_id               UUID         NOT NULL UNIQUE REFERENCES app_user (id),
    clinic_id             UUID         NOT NULL REFERENCES clinic (id),
    assigned_clinician_id UUID         REFERENCES clinician (id),
    date_of_birth         DATE,
    sex                   VARCHAR(8)   CHECK (sex IN ('MALE', 'FEMALE', 'OTHER')),
    surgery_type          VARCHAR(120),
    surgery_date          DATE,
    discharge_date        DATE,
    risk_level            VARCHAR(8)   NOT NULL DEFAULT 'STABLE' CHECK (risk_level IN ('HIGH', 'WATCH', 'STABLE')),
    emergency_phone       VARCHAR(20),
    timezone              VARCHAR(64)  NOT NULL DEFAULT 'Asia/Dhaka',
    created_at            TIMESTAMPTZ  NOT NULL,
    updated_at            TIMESTAMPTZ  NOT NULL,
    deleted_at            TIMESTAMPTZ
);
CREATE INDEX idx_patient_clinic ON patient (clinic_id);
-- clinician patient list: filter by clinician, sort by risk
CREATE INDEX idx_patient_clinician_risk ON patient (assigned_clinician_id, risk_level);
CREATE INDEX idx_patient_updated ON patient (updated_at);

CREATE TABLE family_contact (
    id              UUID         PRIMARY KEY,
    patient_id      UUID         NOT NULL REFERENCES patient (id),
    user_id         UUID         REFERENCES app_user (id),
    name            VARCHAR(120) NOT NULL,
    phone           VARCHAR(20)  NOT NULL,
    relationship    VARCHAR(60),
    receives_alerts BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_family_contact_patient ON family_contact (patient_id);
CREATE INDEX idx_family_contact_user ON family_contact (user_id);

CREATE TABLE medication (
    id           UUID         PRIMARY KEY,
    patient_id   UUID         NOT NULL REFERENCES patient (id),
    name         VARCHAR(120) NOT NULL,
    dose         VARCHAR(60)  NOT NULL,
    instructions VARCHAR(500),
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    deleted_at   TIMESTAMPTZ
);
CREATE INDEX idx_medication_patient ON medication (patient_id, updated_at);

CREATE TABLE medication_schedule (
    id            UUID        PRIMARY KEY,
    medication_id UUID        NOT NULL REFERENCES medication (id),
    time_of_day   TIME        NOT NULL,
    -- bitmask: bit 0 = Monday ... bit 6 = Sunday; 127 = every day
    days_of_week  SMALLINT    NOT NULL DEFAULT 127 CHECK (days_of_week BETWEEN 1 AND 127),
    created_at    TIMESTAMPTZ NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL,
    deleted_at    TIMESTAMPTZ
);
CREATE INDEX idx_medication_schedule_medication ON medication_schedule (medication_id);
CREATE INDEX idx_medication_schedule_updated ON medication_schedule (updated_at);

CREATE TABLE medication_log (
    id                     UUID        PRIMARY KEY,
    patient_id             UUID        NOT NULL REFERENCES patient (id),
    medication_schedule_id UUID        NOT NULL REFERENCES medication_schedule (id),
    scheduled_for          TIMESTAMPTZ NOT NULL,
    taken                  BOOLEAN     NOT NULL,
    logged_at              TIMESTAMPTZ NOT NULL,
    created_at             TIMESTAMPTZ NOT NULL,
    updated_at             TIMESTAMPTZ NOT NULL,
    deleted_at             TIMESTAMPTZ,
    CONSTRAINT uq_medication_log_dose UNIQUE (medication_schedule_id, scheduled_for)
);
CREATE INDEX idx_medication_log_patient ON medication_log (patient_id, scheduled_for DESC);
CREATE INDEX idx_medication_log_updated ON medication_log (patient_id, updated_at);
