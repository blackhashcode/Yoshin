-- Alert settings, alerts and per-recipient delivery.

CREATE TABLE alert_setting (
    id          UUID        PRIMARY KEY,
    clinic_id   UUID        NOT NULL REFERENCES clinic (id),
    patient_id  UUID        REFERENCES patient (id),   -- NULL = clinic default
    key         VARCHAR(40) NOT NULL CHECK (key IN ('missedCheckinHours', 'missedDosesInRow', 'worseningDays',
                                                    'systolicMax', 'systolicMin', 'heartRateMax', 'heartRateMin')),
    value       INTEGER     NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL
);
-- one clinic default per key, one override per patient per key
CREATE UNIQUE INDEX uq_alert_setting_clinic_default ON alert_setting (clinic_id, key) WHERE patient_id IS NULL;
CREATE UNIQUE INDEX uq_alert_setting_patient ON alert_setting (patient_id, key) WHERE patient_id IS NOT NULL;

CREATE TABLE alert (
    id                 UUID         PRIMARY KEY,
    patient_id         UUID         NOT NULL REFERENCES patient (id),
    type               VARCHAR(24)  NOT NULL CHECK (type IN ('MISSED_CHECKIN', 'MISSED_MEDICATION', 'WORSENING_TREND',
                                                             'VITAL_OUT_OF_RANGE', 'EMERGENCY_ANSWER')),
    severity           VARCHAR(8)   NOT NULL CHECK (severity IN ('HIGH', 'WATCH')),
    message_key        VARCHAR(100) NOT NULL,
    details            JSONB        NOT NULL DEFAULT '{}'::jsonb,
    status             VARCHAR(16)  NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'ACKNOWLEDGED', 'RESOLVED')),
    acknowledged_by    UUID         REFERENCES clinician (id),
    acknowledged_at    TIMESTAMPTZ,
    resolved_by        UUID         REFERENCES clinician (id),
    resolved_at        TIMESTAMPTZ,
    resolution_note    VARCHAR(1000),
    source_check_in_id UUID         REFERENCES check_in (id),
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    deleted_at         TIMESTAMPTZ
);
CREATE INDEX idx_alert_patient_status ON alert (patient_id, status);
CREATE INDEX idx_alert_severity_created ON alert (severity, created_at);
CREATE INDEX idx_alert_updated ON alert (patient_id, updated_at);
CREATE INDEX idx_alert_source_check_in ON alert (source_check_in_id);
CREATE INDEX idx_alert_acknowledged_by ON alert (acknowledged_by);
CREATE INDEX idx_alert_resolved_by ON alert (resolved_by);

CREATE TABLE alert_recipient (
    id           UUID        PRIMARY KEY,
    alert_id     UUID        NOT NULL REFERENCES alert (id) ON DELETE CASCADE,
    user_id      UUID        NOT NULL REFERENCES app_user (id),
    channel      VARCHAR(8)  NOT NULL DEFAULT 'IN_APP' CHECK (channel IN ('IN_APP', 'PUSH', 'SMS')),
    delivered_at TIMESTAMPTZ,
    read_at      TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_alert_recipient UNIQUE (alert_id, user_id, channel)
);
CREATE INDEX idx_alert_recipient_user ON alert_recipient (user_id, read_at);
