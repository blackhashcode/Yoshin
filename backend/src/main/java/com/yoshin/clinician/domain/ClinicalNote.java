package com.yoshin.clinician.domain;

import com.yoshin.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "clinical_note")
public class ClinicalNote extends BaseEntity {

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "clinician_id", nullable = false)
    private UUID clinicianId;

    @Column(nullable = false, length = 4000)
    private String body;

    protected ClinicalNote() {}

    public ClinicalNote(UUID patientId, UUID clinicianId, String body) {
        this.patientId = patientId;
        this.clinicianId = clinicianId;
        this.body = body;
    }

    public UUID getPatientId() { return patientId; }
    public UUID getClinicianId() { return clinicianId; }
    public String getBody() { return body; }
}
