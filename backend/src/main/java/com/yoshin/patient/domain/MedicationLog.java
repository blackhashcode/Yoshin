package com.yoshin.patient.domain;

import com.yoshin.common.persistence.SyncedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One scheduled dose, taken or missed. Created on the device (client UUID); unique per schedule + time. */
@Entity
@Table(name = "medication_log")
public class MedicationLog extends SyncedEntity {

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "medication_schedule_id", nullable = false)
    private UUID medicationScheduleId;

    @Column(name = "scheduled_for", nullable = false)
    private Instant scheduledFor;

    @Column(nullable = false)
    private boolean taken;

    @Column(name = "logged_at", nullable = false)
    private Instant loggedAt;

    protected MedicationLog() {}

    public MedicationLog(UUID id, UUID patientId, UUID medicationScheduleId, Instant scheduledFor,
                         boolean taken, Instant loggedAt) {
        super(id);
        this.patientId = patientId;
        this.medicationScheduleId = medicationScheduleId;
        this.scheduledFor = scheduledFor;
        this.taken = taken;
        this.loggedAt = loggedAt;
    }

    public UUID getPatientId() { return patientId; }
    public UUID getMedicationScheduleId() { return medicationScheduleId; }
    public Instant getScheduledFor() { return scheduledFor; }
    public boolean isTaken() { return taken; }
    public Instant getLoggedAt() { return loggedAt; }
}
