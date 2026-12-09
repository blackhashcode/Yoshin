package com.yoshin.exercise.domain;

import com.yoshin.common.persistence.SyncedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Logged on the device (client UUID). */
@Entity
@Table(name = "exercise_session")
public class ExerciseSession extends SyncedEntity {

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "exercise_id", nullable = false)
    private UUID exerciseId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(nullable = false)
    private boolean completed;

    @Column(name = "safety_check_passed", nullable = false)
    private boolean safetyCheckPassed;

    protected ExerciseSession() {}

    public ExerciseSession(UUID id, UUID patientId, UUID exerciseId, Instant startedAt,
                           boolean completed, boolean safetyCheckPassed) {
        super(id);
        this.patientId = patientId;
        this.exerciseId = exerciseId;
        this.startedAt = startedAt;
        this.completed = completed;
        this.safetyCheckPassed = safetyCheckPassed;
    }

    public UUID getPatientId() { return patientId; }
    public UUID getExerciseId() { return exerciseId; }
    public Instant getStartedAt() { return startedAt; }
    public boolean isCompleted() { return completed; }
    public boolean isSafetyCheckPassed() { return safetyCheckPassed; }
}
