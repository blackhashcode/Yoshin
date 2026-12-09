package com.yoshin.alert.domain;

import com.yoshin.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

/** A rule threshold. {@code patientId == null} is the clinic default; otherwise a per-patient override. */
@Entity
@Table(name = "alert_setting")
public class AlertSetting extends BaseEntity {

    @Column(name = "clinic_id", nullable = false)
    private UUID clinicId;

    @Column(name = "patient_id")
    private UUID patientId;

    @Convert(converter = AlertSettingKeyConverter.class)
    @Column(nullable = false)
    private AlertSettingKey key;

    @Column(nullable = false)
    private int value;

    protected AlertSetting() {}

    public AlertSetting(UUID clinicId, UUID patientId, AlertSettingKey key, int value) {
        this.clinicId = clinicId;
        this.patientId = patientId;
        this.key = key;
        this.value = value;
    }

    public UUID getClinicId() { return clinicId; }
    public UUID getPatientId() { return patientId; }
    public AlertSettingKey getKey() { return key; }
    public int getValue() { return value; }
    public void setValue(int value) { this.value = value; }
}
