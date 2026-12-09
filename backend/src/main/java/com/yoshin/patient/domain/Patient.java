package com.yoshin.patient.domain;

import com.yoshin.common.persistence.SyncedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

@Entity
@Table(name = "patient")
public class Patient extends SyncedEntity {

    public static final String DEFAULT_TIMEZONE = "Asia/Dhaka";

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "clinic_id", nullable = false)
    private UUID clinicId;

    @Column(name = "assigned_clinician_id")
    private UUID assignedClinicianId;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    private Sex sex;

    @Column(name = "surgery_type")
    private String surgeryType;

    @Column(name = "surgery_date")
    private LocalDate surgeryDate;

    @Column(name = "discharge_date")
    private LocalDate dischargeDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false)
    private RiskLevel riskLevel = RiskLevel.STABLE;

    @Column(name = "emergency_phone")
    private String emergencyPhone;

    @Column(nullable = false)
    private String timezone = DEFAULT_TIMEZONE;

    protected Patient() {}

    public Patient(UUID userId, UUID clinicId, UUID assignedClinicianId) {
        this.userId = userId;
        this.clinicId = clinicId;
        this.assignedClinicianId = assignedClinicianId;
    }

    public ZoneId zoneId() {
        return ZoneId.of(timezone);
    }

    public UUID getUserId() { return userId; }
    public UUID getClinicId() { return clinicId; }
    public UUID getAssignedClinicianId() { return assignedClinicianId; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public Sex getSex() { return sex; }
    public String getSurgeryType() { return surgeryType; }
    public LocalDate getSurgeryDate() { return surgeryDate; }
    public LocalDate getDischargeDate() { return dischargeDate; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public String getEmergencyPhone() { return emergencyPhone; }
    public String getTimezone() { return timezone; }

    public void setAssignedClinicianId(UUID assignedClinicianId) { this.assignedClinicianId = assignedClinicianId; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public void setSex(Sex sex) { this.sex = sex; }
    public void setSurgeryType(String surgeryType) { this.surgeryType = surgeryType; }
    public void setSurgeryDate(LocalDate surgeryDate) { this.surgeryDate = surgeryDate; }
    public void setDischargeDate(LocalDate dischargeDate) { this.dischargeDate = dischargeDate; }
    public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }
    public void setEmergencyPhone(String emergencyPhone) { this.emergencyPhone = emergencyPhone; }

    public void setTimezone(String timezone) {
        ZoneId.of(timezone); // fail fast on an invalid zone id
        this.timezone = timezone;
    }
}
