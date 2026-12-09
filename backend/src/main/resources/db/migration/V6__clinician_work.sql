-- Clinical notes and follow-up tasks.

CREATE TABLE clinical_note (
    id           UUID          PRIMARY KEY,
    patient_id   UUID          NOT NULL REFERENCES patient (id),
    clinician_id UUID          NOT NULL REFERENCES clinician (id),
    body         VARCHAR(4000) NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL,
    updated_at   TIMESTAMPTZ   NOT NULL
);
CREATE INDEX idx_clinical_note_patient ON clinical_note (patient_id, created_at DESC);
CREATE INDEX idx_clinical_note_clinician ON clinical_note (clinician_id);

CREATE TABLE follow_up_task (
    id           UUID         PRIMARY KEY,
    patient_id   UUID         NOT NULL REFERENCES patient (id),
    clinician_id UUID         NOT NULL REFERENCES clinician (id),
    title        VARCHAR(200) NOT NULL,
    due_date     DATE,
    status       VARCHAR(8)   NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'DONE')),
    completed_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_follow_up_task_clinician ON follow_up_task (clinician_id, status, due_date);
CREATE INDEX idx_follow_up_task_patient ON follow_up_task (patient_id);
