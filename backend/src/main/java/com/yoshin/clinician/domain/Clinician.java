package com.yoshin.clinician.domain;

import com.yoshin.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "clinician")
public class Clinician extends BaseEntity {

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "clinic_id", nullable = false)
    private UUID clinicId;

    private String specialty;

    protected Clinician() {}

    public Clinician(UUID userId, UUID clinicId, String specialty) {
        this.userId = userId;
        this.clinicId = clinicId;
        this.specialty = specialty;
    }

    public UUID getUserId() { return userId; }
    public UUID getClinicId() { return clinicId; }
    public String getSpecialty() { return specialty; }
    public void setSpecialty(String specialty) { this.specialty = specialty; }
}
