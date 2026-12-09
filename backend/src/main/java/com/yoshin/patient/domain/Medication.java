package com.yoshin.patient.domain;

import com.yoshin.common.persistence.SyncedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "medication")
public class Medication extends SyncedEntity {

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String dose;

    private String instructions;

    @Column(nullable = false)
    private boolean active = true;

    protected Medication() {}

    public Medication(UUID patientId, String name, String dose, String instructions) {
        this.patientId = patientId;
        this.name = name;
        this.dose = dose;
        this.instructions = instructions;
    }

    public UUID getPatientId() { return patientId; }
    public String getName() { return name; }
    public String getDose() { return dose; }
    public String getInstructions() { return instructions; }
    public boolean isActive() { return active; }

    public void setName(String name) { this.name = name; }
    public void setDose(String dose) { this.dose = dose; }
    public void setInstructions(String instructions) { this.instructions = instructions; }
    public void setActive(boolean active) { this.active = active; }
}
