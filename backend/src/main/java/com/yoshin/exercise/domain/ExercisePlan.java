package com.yoshin.exercise.domain;

import com.yoshin.common.persistence.SyncedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "exercise_plan")
public class ExercisePlan extends SyncedEntity {

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "exercise_id", nullable = false)
    private UUID exerciseId;

    @Column(name = "frequency_per_week", nullable = false)
    private short frequencyPerWeek;

    @Column(nullable = false)
    private boolean active = true;

    protected ExercisePlan() {}

    public ExercisePlan(UUID patientId, UUID exerciseId, int frequencyPerWeek) {
        this.patientId = patientId;
        this.exerciseId = exerciseId;
        this.frequencyPerWeek = (short) frequencyPerWeek;
    }

    public UUID getPatientId() { return patientId; }
    public UUID getExerciseId() { return exerciseId; }
    public int getFrequencyPerWeek() { return frequencyPerWeek; }
    public boolean isActive() { return active; }

    public void setFrequencyPerWeek(int frequencyPerWeek) { this.frequencyPerWeek = (short) frequencyPerWeek; }
    public void setActive(boolean active) { this.active = active; }
}
