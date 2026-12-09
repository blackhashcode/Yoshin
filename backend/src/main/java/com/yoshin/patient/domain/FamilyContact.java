package com.yoshin.patient.domain;

import com.yoshin.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "family_contact")
public class FamilyContact extends BaseEntity {

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    /** FAMILY-role account; null until the family member registers. */
    @Column(name = "user_id")
    private UUID userId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String phone;

    private String relationship;

    @Column(name = "receives_alerts", nullable = false)
    private boolean receivesAlerts = true;

    protected FamilyContact() {}

    public FamilyContact(UUID patientId, String name, String phone, String relationship) {
        this.patientId = patientId;
        this.name = name;
        this.phone = phone;
        this.relationship = relationship;
    }

    public UUID getPatientId() { return patientId; }
    public UUID getUserId() { return userId; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getRelationship() { return relationship; }
    public boolean isReceivesAlerts() { return receivesAlerts; }

    public void linkUser(UUID userId) { this.userId = userId; }
    public void setName(String name) { this.name = name; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setRelationship(String relationship) { this.relationship = relationship; }
    public void setReceivesAlerts(boolean receivesAlerts) { this.receivesAlerts = receivesAlerts; }
}
