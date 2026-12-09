-- Exercise catalogue, plans and sessions.

CREATE TABLE exercise (
    id               UUID         PRIMARY KEY,
    title_en         VARCHAR(200) NOT NULL,
    title_bn         VARCHAR(200),
    title_ja         VARCHAR(200),
    video_url        VARCHAR(500),
    duration_minutes SMALLINT     NOT NULL CHECK (duration_minutes > 0),
    safety_questions JSONB        NOT NULL DEFAULT '[]'::jsonb,
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL
);

CREATE TABLE exercise_plan (
    id                 UUID        PRIMARY KEY,
    patient_id         UUID        NOT NULL REFERENCES patient (id),
    exercise_id        UUID        NOT NULL REFERENCES exercise (id),
    frequency_per_week SMALLINT    NOT NULL CHECK (frequency_per_week BETWEEN 1 AND 21),
    active             BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ NOT NULL,
    updated_at         TIMESTAMPTZ NOT NULL,
    deleted_at         TIMESTAMPTZ
);
CREATE INDEX idx_exercise_plan_patient ON exercise_plan (patient_id, updated_at);
CREATE INDEX idx_exercise_plan_exercise ON exercise_plan (exercise_id);

CREATE TABLE exercise_session (
    id                  UUID        PRIMARY KEY,
    patient_id          UUID        NOT NULL REFERENCES patient (id),
    exercise_id         UUID        NOT NULL REFERENCES exercise (id),
    started_at          TIMESTAMPTZ NOT NULL,
    completed           BOOLEAN     NOT NULL DEFAULT FALSE,
    safety_check_passed BOOLEAN     NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL,
    updated_at          TIMESTAMPTZ NOT NULL,
    deleted_at          TIMESTAMPTZ
);
CREATE INDEX idx_exercise_session_patient ON exercise_session (patient_id, started_at DESC);
CREATE INDEX idx_exercise_session_updated ON exercise_session (patient_id, updated_at);
CREATE INDEX idx_exercise_session_exercise ON exercise_session (exercise_id);
