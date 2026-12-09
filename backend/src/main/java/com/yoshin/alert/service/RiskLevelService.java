package com.yoshin.alert.service;

import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.domain.RiskLevel;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * docs/data-model.md "Risk level derivation": any OPEN HIGH alert → HIGH, else any OPEN WATCH → WATCH,
 * else STABLE. Call after an alert is created, acknowledged or resolved.
 */
@Service
public class RiskLevelService {

    private final AlertRepository alerts;

    public RiskLevelService(AlertRepository alerts) {
        this.alerts = alerts;
    }

    @Transactional
    public RiskLevel recalculate(Patient patient) {
        List<Object[]> open = alerts.findOpenSeverities(List.of(patient.getId()));
        RiskLevel level = derive(open.stream().map(r -> (AlertSeverity) r[1]).toList());
        if (patient.getRiskLevel() != level) {
            patient.setRiskLevel(level);
        }
        return level;
    }

    static RiskLevel derive(List<AlertSeverity> openSeverities) {
        if (openSeverities.contains(AlertSeverity.HIGH)) {
            return RiskLevel.HIGH;
        }
        if (openSeverities.contains(AlertSeverity.WATCH)) {
            return RiskLevel.WATCH;
        }
        return RiskLevel.STABLE;
    }
}
