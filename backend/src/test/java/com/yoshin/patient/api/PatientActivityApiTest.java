package com.yoshin.patient.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.domain.AlertType;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.exercise.domain.Exercise;
import com.yoshin.exercise.repository.ExerciseRepository;
import com.yoshin.patient.domain.Medication;
import com.yoshin.patient.domain.MedicationSchedule;
import com.yoshin.patient.repository.MedicationRepository;
import com.yoshin.patient.repository.MedicationScheduleRepository;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import java.time.DayOfWeek;
import java.time.Duration;
import java.util.EnumSet;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Medication logs and exercise sessions from the patient app. */
@ApiIntegrationTest
class PatientActivityApiTest {

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;
    @Autowired MedicationRepository medications;
    @Autowired MedicationScheduleRepository schedules;
    @Autowired ExerciseRepository exercises;
    @Autowired AlertRepository alerts;

    Account patient;
    MedicationSchedule schedule;

    @BeforeEach
    void setUp() {
        Clinic clinic = accounts.clinicWithAlertDefaults();
        patient = accounts.patient(clinic, accounts.clinician(clinic));
        schedule = scheduleFor(patient);
    }

    MedicationSchedule scheduleFor(Account who) {
        Medication m = medications.save(new Medication(who.current().patientId(), "Aspirin", "75 mg", null));
        return schedules.save(new MedicationSchedule(m.getId(), LocalTime.of(8, 0), EnumSet.allOf(DayOfWeek.class)));
    }

    static String dose(UUID id, UUID scheduleId, Instant scheduledFor, boolean taken) {
        return """
                {"id":"%s","medicationScheduleId":"%s","scheduledFor":"%s","taken":%s,"loggedAt":"%s"}
                """.formatted(id, scheduleId, scheduledFor, taken, Instant.now());
    }

    ResultActions logDose(String body) throws Exception {
        return mvc.perform(post("/api/v1/me/medication-logs").header("Authorization", accounts.bearer(patient))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions logSession(Account who, String body) throws Exception {
        return mvc.perform(post("/api/v1/me/exercise-sessions").header("Authorization", accounts.bearer(who))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void takenDoseIsLogged() throws Exception {
        UUID id = UUID.randomUUID();
        logDose(dose(id, schedule.getId(), Instant.now().minus(Duration.ofHours(1)), true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.log.id").value(id.toString()))
                .andExpect(jsonPath("$.log.taken").value(true))
                .andExpect(jsonPath("$.riskLevel").value("STABLE"));
    }

    @Test
    void twoMissedDosesInARowRaiseAMissedMedicationAlert() throws Exception {
        Instant today = Instant.now().truncatedTo(ChronoUnit.MINUTES);
        logDose(dose(UUID.randomUUID(), schedule.getId(), today.minus(Duration.ofDays(1)), false))
                .andExpect(jsonPath("$.riskLevel").value("STABLE"));

        logDose(dose(UUID.randomUUID(), schedule.getId(), today.minus(Duration.ofMinutes(1)), false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.riskLevel").value("WATCH"));

        assertThat(alerts.findByPatientIdAndStatusAndDeletedAtIsNull(patient.current().patientId(), AlertStatus.OPEN))
                .extracting(a -> a.getType()).containsExactly(AlertType.MISSED_MEDICATION);
    }

    @Test
    void theSameDoseIsLoggedOnceAndTheFirstAnswerWins() throws Exception {
        Instant at = Instant.now().minus(Duration.ofHours(1)).truncatedTo(ChronoUnit.SECONDS);
        UUID first = UUID.randomUUID();
        logDose(dose(first, schedule.getId(), at, true)).andExpect(status().isCreated());

        // a second device sends the same dose with a different id
        logDose(dose(UUID.randomUUID(), schedule.getId(), at, false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.log.id").value(first.toString()))
                .andExpect(jsonPath("$.log.taken").value(true));
    }

    @Test
    void anotherPatientsScheduleIsNotFound() throws Exception {
        Account other = accounts.patient(accounts.clinicWithAlertDefaults(), null);
        MedicationSchedule theirs = scheduleFor(other);

        logDose(dose(UUID.randomUUID(), theirs.getId(), Instant.now(), true)).andExpect(status().isNotFound());
    }

    @Test
    void exerciseSessionIsLoggedIdempotently() throws Exception {
        Exercise exercise = exercises.save(new Exercise("Walking", 10));
        UUID id = UUID.randomUUID();
        String body = """
                {"id":"%s","exerciseId":"%s","startedAt":"%s","completed":true,"safetyCheckPassed":true}
                """.formatted(id, exercise.getId(), Instant.now().minus(Duration.ofMinutes(20)));

        logSession(patient, body).andExpect(status().isCreated()).andExpect(jsonPath("$.completed").value(true));
        logSession(patient, body).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void exerciseSessionForAnUnknownExerciseIsNotFound() throws Exception {
        logSession(patient, """
                {"id":"%s","exerciseId":"%s","startedAt":"%s","completed":true,"safetyCheckPassed":true}
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), Instant.now()))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyPatientsCanLogActivity() throws Exception {
        Account family = accounts.family(patient, true);
        mvc.perform(post("/api/v1/me/medication-logs").header("Authorization", accounts.bearer(family))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dose(UUID.randomUUID(), schedule.getId(), Instant.now(), true)))
                .andExpect(status().isForbidden());
        logSession(family, "{}").andExpect(status().isForbidden());
    }
}
