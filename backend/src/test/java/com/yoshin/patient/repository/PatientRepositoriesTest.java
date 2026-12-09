package com.yoshin.patient.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yoshin.clinician.domain.Clinic;
import com.yoshin.clinician.domain.Clinician;
import com.yoshin.patient.domain.FamilyContact;
import com.yoshin.patient.domain.Medication;
import com.yoshin.patient.domain.MedicationLog;
import com.yoshin.patient.domain.MedicationSchedule;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.support.RepositoryTest;
import com.yoshin.support.TestFixtures;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

@RepositoryTest
class PatientRepositoriesTest {

    @Autowired PatientRepository patients;
    @Autowired FamilyContactRepository contacts;
    @Autowired MedicationRepository medications;
    @Autowired MedicationScheduleRepository schedules;
    @Autowired MedicationLogRepository logs;
    @Autowired TestFixtures fixtures;
    @Autowired TestEntityManager em;
    @Autowired JdbcTemplate jdbc;

    Clinic clinic;
    Clinician clinician;

    @BeforeEach
    void setUp() {
        clinic = fixtures.clinic();
        clinician = fixtures.clinician(clinic);
    }

    private MedicationSchedule everyDayAt(Medication med, int hour) {
        return schedules.save(new MedicationSchedule(med.getId(), LocalTime.of(hour, 0), EnumSet.allOf(DayOfWeek.class)));
    }

    @Test
    void clinicianSeesOnlyAssignedNonDeletedPatients() {
        Patient high = fixtures.patient(clinic, clinician);
        high.setRiskLevel(RiskLevel.HIGH);
        Patient stable = fixtures.patient(clinic, clinician);
        Patient deleted = fixtures.patient(clinic, clinician);
        deleted.softDelete(Instant.now());
        fixtures.patient(clinic, fixtures.clinician(clinic)); // someone else's patient
        em.flush();

        Page<Patient> page = patients.findByAssignedClinicianIdAndDeletedAtIsNull(clinician.getId(), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Patient::getId).containsExactlyInAnyOrder(high.getId(), stable.getId());
        assertThat(patients.findByAssignedClinicianIdAndRiskLevelAndDeletedAtIsNull(
                clinician.getId(), RiskLevel.HIGH, PageRequest.of(0, 20)).getContent())
                .extracting(Patient::getId).containsExactly(high.getId());
        assertThat(patients.findByIdAndAssignedClinicianIdAndDeletedAtIsNull(stable.getId(), UUID.randomUUID()))
                .isEmpty();
    }

    @Test
    void patientDefaultsToDhakaTimezoneAndStableRisk() {
        Patient p = fixtures.patient(clinic, clinician);
        em.flush();
        em.clear();

        Patient loaded = patients.findById(p.getId()).orElseThrow();
        assertThat(loaded.getTimezone()).isEqualTo("Asia/Dhaka");
        assertThat(loaded.getRiskLevel()).isEqualTo(RiskLevel.STABLE);
    }

    @Test
    void invalidTimezoneIsRejected() {
        Patient p = fixtures.patient(clinic, clinician);
        assertThatThrownBy(() -> p.setTimezone("Mars/Olympus")).isInstanceOf(Exception.class);
    }

    @Test
    void familyContactsWhoReceiveAlertsAndHaveAccounts() {
        Patient p = fixtures.patient(clinic, clinician);
        UUID familyUserId = fixtures.patient(clinic, clinician).getUserId(); // any existing user row
        FamilyContact registered = new FamilyContact(p.getId(), "Sumi", "+8801710000099", "Spouse");
        registered.linkUser(familyUserId);
        contacts.save(registered);
        contacts.save(new FamilyContact(p.getId(), "Not registered", "+8801710000098", "Son"));
        FamilyContact optedOut = new FamilyContact(p.getId(), "Opted out", "+8801710000097", "Daughter");
        optedOut.linkUser(familyUserId);
        optedOut.setReceivesAlerts(false);
        contacts.save(optedOut);
        em.flush();

        assertThat(contacts.findByPatientId(p.getId())).hasSize(3);
        assertThat(contacts.findByPatientIdAndReceivesAlertsIsTrueAndUserIdIsNotNull(p.getId()))
                .extracting(FamilyContact::getName).containsExactly("Sumi");
    }

    @Test
    void scheduleDaysRoundTripThroughBitmask() {
        Patient p = fixtures.patient(clinic, clinician);
        Medication med = medications.save(new Medication(p.getId(), "Aspirin", "75 mg", null));
        Set<DayOfWeek> mwf = EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
        MedicationSchedule s = schedules.save(new MedicationSchedule(med.getId(), LocalTime.of(8, 0), mwf));
        em.flush();
        em.clear();

        Short mask = jdbc.queryForObject("select days_of_week from medication_schedule where id = ?", Short.class, s.getId());
        assertThat(mask).isEqualTo((short) 0b0010101);
        MedicationSchedule loaded = schedules.findById(s.getId()).orElseThrow();
        assertThat(loaded.getDaysOfWeek()).isEqualTo(mwf);
        assertThat(loaded.appliesOn(DayOfWeek.TUESDAY)).isFalse();
    }

    @Test
    void scheduleNeedsAtLeastOneDay() {
        assertThatThrownBy(() -> new MedicationSchedule(UUID.randomUUID(), LocalTime.NOON, Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void doseCanOnlyBeLoggedOncePerScheduleAndTime() {
        Patient p = fixtures.patient(clinic, clinician);
        Medication med = medications.save(new Medication(p.getId(), "Aspirin", "75 mg", null));
        MedicationSchedule s = everyDayAt(med, 8);
        Instant slot = Instant.parse("2026-12-01T02:00:00Z");
        logs.saveAndFlush(new MedicationLog(UUID.randomUUID(), p.getId(), s.getId(), slot, true, slot));

        assertThatThrownBy(() -> logs.saveAndFlush(
                new MedicationLog(UUID.randomUUID(), p.getId(), s.getId(), slot, false, slot)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void clientGeneratedIdIsKept() {
        Patient p = fixtures.patient(clinic, clinician);
        Medication med = medications.save(new Medication(p.getId(), "Aspirin", "75 mg", null));
        MedicationSchedule s = everyDayAt(med, 8);
        UUID clientId = UUID.randomUUID();
        Instant slot = Instant.parse("2026-12-02T02:00:00Z");

        logs.saveAndFlush(new MedicationLog(clientId, p.getId(), s.getId(), slot, true, slot));
        em.clear();

        assertThat(logs.findById(clientId)).isPresent();
        assertThat(logs.findByMedicationScheduleIdAndScheduledFor(s.getId(), slot)).isPresent();
    }

    @Test
    void changedSchedulesForPatientIncludeSoftDeleted() {
        Patient p = fixtures.patient(clinic, clinician);
        Medication med = medications.save(new Medication(p.getId(), "Metoprolol", "25 mg", null));
        MedicationSchedule am = everyDayAt(med, 8);
        MedicationSchedule pm = everyDayAt(med, 20);
        pm.softDelete(Instant.now());
        Patient other = fixtures.patient(clinic, clinician);
        everyDayAt(medications.save(new Medication(other.getId(), "Aspirin", "75 mg", null)), 12);
        em.flush();

        List<MedicationSchedule> changed = schedules.findChangedForPatient(p.getId(), Instant.now().minus(1, ChronoUnit.HOURS));

        assertThat(changed).extracting(MedicationSchedule::getId).containsExactlyInAnyOrder(am.getId(), pm.getId());
        assertThat(schedules.findByMedicationIdInAndDeletedAtIsNull(List.of(med.getId())))
                .extracting(MedicationSchedule::getId).containsExactly(am.getId());
    }
}
