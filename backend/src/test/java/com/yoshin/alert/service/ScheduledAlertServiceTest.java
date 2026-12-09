package com.yoshin.alert.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.alert.domain.Alert;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.domain.AlertType;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.patient.domain.Medication;
import com.yoshin.patient.domain.MedicationSchedule;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.repository.MedicationRepository;
import com.yoshin.patient.repository.MedicationScheduleRepository;
import com.yoshin.patient.repository.PatientRepository;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import jakarta.persistence.EntityManager;
import java.time.DayOfWeek;
import java.time.Duration;
import java.util.EnumSet;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** The periodic rules (missed check-in, missed doses) against the real database. */
@ApiIntegrationTest
class ScheduledAlertServiceTest {

    @Autowired ScheduledAlertService service;
    @Autowired TestAccounts accounts;
    @Autowired PatientRepository patients;
    @Autowired CheckInRepository checkIns;
    @Autowired MedicationRepository medications;
    @Autowired MedicationScheduleRepository schedules;
    @Autowired AlertRepository alerts;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;

    Account patient;
    UUID patientId;

    @BeforeEach
    void setUp() {
        Clinic clinic = accounts.clinicWithAlertDefaults();
        patient = accounts.patient(clinic, accounts.clinician(clinic));
        patientId = patient.current().patientId();
    }

    /** Pretend the patient registered {@code age} ago. */
    void registeredAgo(Duration age) {
        em.flush();
        jdbc.update("update patient set created_at = ? where id = ?",
                java.sql.Timestamp.from(Instant.now().minus(age)), patientId);
        em.clear();
    }

    List<Alert> openAlerts() {
        return alerts.findByPatientIdAndStatusAndDeletedAtIsNull(patientId, AlertStatus.OPEN);
    }

    @Test
    void raisesMissedCheckinOnceAndUpdatesRiskLevel() {
        registeredAgo(Duration.ofDays(5));
        checkIns.save(CheckIn.builder(UUID.randomUUID(), patientId, Instant.now().minus(Duration.ofHours(40))).build());

        assertThat(service.evaluate(patientId)).isEqualTo(1);
        assertThat(service.evaluate(patientId)).as("not repeated while the alert is open").isZero();

        assertThat(openAlerts()).extracting(Alert::getType).containsExactly(AlertType.MISSED_CHECKIN);
        assertThat(patients.findById(patientId).orElseThrow().getRiskLevel()).isEqualTo(RiskLevel.WATCH);
    }

    @Test
    void recentCheckInRaisesNothing() {
        registeredAgo(Duration.ofDays(5));
        checkIns.save(CheckIn.builder(UUID.randomUUID(), patientId, Instant.now().minus(Duration.ofHours(3))).build());

        assertThat(service.evaluate(patientId)).isZero();
        assertThat(openAlerts()).isEmpty();
    }

    @Test
    void newPatientWithoutCheckInsIsNotFlaggedYet() {
        assertThat(service.evaluate(patientId)).isZero();
    }

    @Test
    void unloggedDosesPastTheGracePeriodRaiseMissedMedication() {
        checkIns.save(CheckIn.builder(UUID.randomUUID(), patientId, Instant.now()).build());
        Medication m = medications.save(new Medication(patientId, "Aspirin", "75 mg", null));
        MedicationSchedule s = schedules.save(new MedicationSchedule(m.getId(), LocalTime.of(8, 0),
                EnumSet.allOf(DayOfWeek.class)));
        em.flush();
        jdbc.update("update medication_schedule set created_at = ? where id = ?",
                java.sql.Timestamp.from(Instant.now().minus(Duration.ofDays(3))), s.getId());
        em.clear();

        assertThat(service.evaluate(patientId)).isEqualTo(1);
        assertThat(openAlerts()).extracting(Alert::getType).containsExactly(AlertType.MISSED_MEDICATION);
    }

    @Test
    void evaluatesEveryPatient() {
        registeredAgo(Duration.ofDays(5));

        assertThat(service.evaluateAllPatients()).isGreaterThanOrEqualTo(1);
        assertThat(openAlerts()).extracting(Alert::getType).containsExactly(AlertType.MISSED_CHECKIN);
    }
}
