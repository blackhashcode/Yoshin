package com.yoshin.alert.service;

import static com.yoshin.alert.domain.AlertSeverity.HIGH;
import static com.yoshin.alert.domain.AlertSeverity.WATCH;
import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.patient.domain.RiskLevel;
import java.util.List;
import org.junit.jupiter.api.Test;

class RiskLevelServiceTest {

    @Test
    void anyOpenHighAlertMakesThePatientHigh() {
        assertThat(RiskLevelService.derive(List.of(WATCH, HIGH, WATCH))).isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void onlyWatchAlertsMakeThePatientWatch() {
        assertThat(RiskLevelService.derive(List.of(WATCH))).isEqualTo(RiskLevel.WATCH);
    }

    @Test
    void noOpenAlertsMeansStable() {
        assertThat(RiskLevelService.derive(List.of())).isEqualTo(RiskLevel.STABLE);
    }
}
