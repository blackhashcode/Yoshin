package com.yoshin.alert.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yoshin.alert.domain.Alert;
import com.yoshin.alert.domain.AlertRecipient;
import com.yoshin.alert.domain.AlertSetting;
import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.domain.AlertType;
import com.yoshin.alert.domain.DeliveryChannel;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.clinician.domain.Clinician;
import com.yoshin.patient.domain.Patient;
import com.yoshin.support.RepositoryTest;
import com.yoshin.support.TestFixtures;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

@RepositoryTest
class AlertRepositoriesTest {

    @Autowired AlertRepository alerts;
    @Autowired AlertSettingRepository settings;
    @Autowired AlertRecipientRepository recipients;
    @Autowired TestFixtures fixtures;
    @Autowired TestEntityManager em;
    @Autowired JdbcTemplate jdbc;

    Clinic clinic;
    Clinician clinician;
    Patient patient;

    @BeforeEach
    void setUp() {
        clinic = fixtures.clinic();
        clinician = fixtures.clinician(clinic);
        patient = fixtures.patient(clinic, clinician);
    }

    private Alert alert(Patient p, AlertType type, AlertSeverity severity) {
        return alerts.save(new Alert(p.getId(), type, severity, "alert." + type.name().toLowerCase(), null, null));
    }

    @Test
    void settingKeyIsStoredAsCamelCase() {
        settings.saveAndFlush(new AlertSetting(clinic.getId(), null, AlertSettingKey.SYSTOLIC_MAX, 160));

        String key = jdbc.queryForObject("select key from alert_setting where clinic_id = ?", String.class, clinic.getId());
        assertThat(key).isEqualTo("systolicMax");
    }

    @Test
    void oneClinicDefaultPerKeyButPatientOverridesAllowed() {
        settings.saveAndFlush(new AlertSetting(clinic.getId(), null, AlertSettingKey.HEART_RATE_MAX, 120));
        settings.saveAndFlush(new AlertSetting(clinic.getId(), patient.getId(), AlertSettingKey.HEART_RATE_MAX, 110));

        assertThatThrownBy(() -> settings.saveAndFlush(
                new AlertSetting(clinic.getId(), null, AlertSettingKey.HEART_RATE_MAX, 130)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void effectiveSettingsIncludeDefaultsAndOwnOverridesOnly() {
        settings.save(new AlertSetting(clinic.getId(), null, AlertSettingKey.HEART_RATE_MAX, 120));
        settings.save(new AlertSetting(clinic.getId(), null, AlertSettingKey.SYSTOLIC_MAX, 160));
        settings.save(new AlertSetting(clinic.getId(), patient.getId(), AlertSettingKey.HEART_RATE_MAX, 110));
        Patient other = fixtures.patient(clinic, clinician);
        settings.save(new AlertSetting(clinic.getId(), other.getId(), AlertSettingKey.SYSTOLIC_MAX, 150));
        em.flush();

        List<AlertSetting> effective = settings.findEffective(clinic.getId(), patient.getId());

        assertThat(effective).hasSize(3);
        assertThat(effective).noneMatch(s -> other.getId().equals(s.getPatientId()));
        assertThat(settings.findByClinicIdAndPatientIdIsNull(clinic.getId())).hasSize(2);
    }

    @Test
    void detailsAreJsonb() {
        Alert a = alerts.saveAndFlush(new Alert(patient.getId(), AlertType.VITAL_OUT_OF_RANGE, AlertSeverity.WATCH,
                "alert.vitalOutOfRange", "{\"systolic\":172,\"limit\":160}", null));

        Integer systolic = jdbc.queryForObject("select (details ->> 'systolic')::int from alert where id = ?",
                Integer.class, a.getId());
        assertThat(systolic).isEqualTo(172);
    }

    @Test
    void clinicianAlertListFiltersByStatusSeverityAndAssignment() {
        Alert high = alert(patient, AlertType.EMERGENCY_ANSWER, AlertSeverity.HIGH);
        Alert watch = alert(patient, AlertType.MISSED_CHECKIN, AlertSeverity.WATCH);
        Alert resolved = alert(patient, AlertType.WORSENING_TREND, AlertSeverity.WATCH);
        resolved.resolve(clinician.getId(), Instant.now(), "Called patient");
        alert(fixtures.patient(clinic, fixtures.clinician(clinic)), AlertType.MISSED_CHECKIN, AlertSeverity.HIGH);
        em.flush();

        assertThat(alerts.findForClinician(clinician.getId(), null, null, null, PageRequest.of(0, 20)).getContent())
                .extracting(Alert::getId).containsExactlyInAnyOrder(high.getId(), watch.getId(), resolved.getId());
        assertThat(alerts.findForClinician(clinician.getId(), AlertStatus.OPEN, AlertSeverity.HIGH, null, PageRequest.of(0, 20))
                .getContent()).extracting(Alert::getId).containsExactly(high.getId());
        assertThat(alerts.findForClinician(clinician.getId(), AlertStatus.RESOLVED, null, null, PageRequest.of(0, 20))
                .getContent()).extracting(Alert::getId).containsExactly(resolved.getId());
    }

    @Test
    void openSeveritiesPerPatient() {
        alert(patient, AlertType.MISSED_CHECKIN, AlertSeverity.WATCH);
        alert(patient, AlertType.EMERGENCY_ANSWER, AlertSeverity.HIGH).acknowledge(clinician.getId(), Instant.now(), null);
        Patient other = fixtures.patient(clinic, clinician);
        alert(other, AlertType.EMERGENCY_ANSWER, AlertSeverity.HIGH);
        em.flush();

        Map<Object, List<Object>> byPatient = alerts.findOpenSeverities(List.of(patient.getId(), other.getId())).stream()
                .collect(Collectors.groupingBy(r -> r[0], Collectors.mapping(r -> r[1], Collectors.toList())));

        assertThat(byPatient.get(patient.getId())).containsExactly(AlertSeverity.WATCH);
        assertThat(byPatient.get(other.getId())).containsExactly(AlertSeverity.HIGH);
    }

    @Test
    void acknowledgeThenResolveRecordsWhoAndWhen() {
        Alert a = alert(patient, AlertType.VITAL_OUT_OF_RANGE, AlertSeverity.WATCH);
        Instant t1 = Instant.now().truncatedTo(ChronoUnit.MICROS);
        a.acknowledge(clinician.getId(), t1, null);
        a.resolve(clinician.getId(), t1.plusSeconds(60), "BP rechecked, normal");
        em.flush();
        em.clear();

        Alert loaded = alerts.findById(a.getId()).orElseThrow();
        assertThat(loaded.getStatus()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(loaded.getAcknowledgedAt()).isEqualTo(t1);
        assertThat(loaded.getResolvedBy()).isEqualTo(clinician.getId());
        assertThat(loaded.getResolutionNote()).isEqualTo("BP rechecked, normal");
        assertThatThrownBy(() -> loaded.acknowledge(clinician.getId(), t1, null)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void recipientIsUniquePerAlertUserAndChannel() {
        Alert a = alert(patient, AlertType.MISSED_CHECKIN, AlertSeverity.WATCH);
        recipients.saveAndFlush(new AlertRecipient(a.getId(), patient.getUserId(), DeliveryChannel.IN_APP));

        assertThatThrownBy(() -> recipients.saveAndFlush(
                new AlertRecipient(a.getId(), patient.getUserId(), DeliveryChannel.IN_APP)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unreadAlertsForUser() {
        Alert a = alert(patient, AlertType.MISSED_CHECKIN, AlertSeverity.WATCH);
        Alert b = alert(patient, AlertType.MISSED_MEDICATION, AlertSeverity.WATCH);
        recipients.save(new AlertRecipient(a.getId(), patient.getUserId(), DeliveryChannel.IN_APP));
        AlertRecipient read = recipients.save(new AlertRecipient(b.getId(), patient.getUserId(), DeliveryChannel.IN_APP));
        read.markRead(Instant.now());
        em.flush();

        assertThat(recipients.findByUserIdAndReadAtIsNull(patient.getUserId()))
                .extracting(AlertRecipient::getAlertId).containsExactly(a.getId());
        assertThat(read.getDeliveredAt()).isNotNull();
    }
}
