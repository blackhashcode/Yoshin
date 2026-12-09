-- Accounts, clinics and clinicians. See docs/data-model.md.

CREATE TABLE app_user (
    id                 UUID         PRIMARY KEY,
    phone              VARCHAR(20)  UNIQUE,
    email              VARCHAR(254) UNIQUE,
    password_hash      VARCHAR(100) NOT NULL,
    role               VARCHAR(16)  NOT NULL CHECK (role IN ('PATIENT', 'FAMILY', 'CLINICIAN', 'ADMIN')),
    display_name       VARCHAR(120) NOT NULL,
    preferred_language VARCHAR(2)   NOT NULL DEFAULT 'EN' CHECK (preferred_language IN ('EN', 'BN', 'JA')),
    active             BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    -- patients/family log in by phone, staff by email
    CONSTRAINT app_user_login_id CHECK (
        (role IN ('PATIENT', 'FAMILY') AND phone IS NOT NULL)
        OR (role IN ('CLINICIAN', 'ADMIN') AND email IS NOT NULL))
);

CREATE TABLE refresh_token (
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_refresh_token_user ON refresh_token (user_id);

CREATE TABLE clinic (
    id         UUID         PRIMARY KEY,
    name       VARCHAR(200) NOT NULL,
    address    VARCHAR(500),
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL
);

CREATE TABLE clinician (
    id         UUID         PRIMARY KEY,
    user_id    UUID         NOT NULL UNIQUE REFERENCES app_user (id),
    clinic_id  UUID         NOT NULL REFERENCES clinic (id),
    specialty  VARCHAR(120),
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_clinician_clinic ON clinician (clinic_id);
