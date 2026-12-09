package com.yoshin.alert.service;

import com.yoshin.alert.domain.AlertSetting;
import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.repository.AlertSettingRepository;
import com.yoshin.patient.domain.Patient;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertSettingsService {

    private final AlertSettingRepository settings;

    public AlertSettingsService(AlertSettingRepository settings) {
        this.settings = settings;
    }

    /** Clinic defaults, then per-patient overrides on top. */
    @Transactional(readOnly = true)
    public AlertThresholds effectiveFor(Patient patient) {
        Map<AlertSettingKey, Integer> values = new EnumMap<>(AlertSettingKey.class);
        var rows = settings.findEffective(patient.getClinicId(), patient.getId());
        rows.stream().filter(s -> s.getPatientId() == null).forEach(s -> values.put(s.getKey(), s.getValue()));
        rows.stream().filter(s -> s.getPatientId() != null).forEach(s -> values.put(s.getKey(), s.getValue()));
        return AlertThresholds.of(values);
    }

    /** For tests and the settings screen: the raw rows. */
    @Transactional(readOnly = true)
    public java.util.List<AlertSetting> clinicDefaults(java.util.UUID clinicId) {
        return settings.findByClinicIdAndPatientIdIsNull(clinicId);
    }
}
