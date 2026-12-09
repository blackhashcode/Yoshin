package com.yoshin.sync.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.domain.AlertType;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.exercise.domain.Exercise;
import com.yoshin.exercise.domain.ExercisePlan;
import com.yoshin.exercise.repository.ExercisePlanRepository;
import com.yoshin.exercise.repository.ExerciseRepository;
import com.yoshin.patient.domain.Medication;
import com.yoshin.patient.domain.MedicationSchedule;
import com.yoshin.patient.repository.MedicationRepository;
import com.yoshin.patient.repository.MedicationScheduleRepository;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import jakarta.persistence.EntityManager;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@ApiIntegrationTest
class SyncApiTest {

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;
    @Autowired MedicationRepository medications;
    @Autowired MedicationScheduleRepository schedules;
    @Autowired ExerciseRepository exercises;
    @Autowired ExercisePlanRepository plans;
    @Autowired CheckInRepository checkIns;
    @Autowired AlertRepository alerts;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;

    Account clinician;
    Account patient;
    Account family;
    Medication medication;
    MedicationSchedule schedule;

    @BeforeEach
    void setUp() {
        Clinic clinic = accounts.clinicWithAlertDefaults();
        clinician = accounts.clinician(clinic);
        patient = accounts.patient(clinic, clinician);
        family = accounts.family(patient, true);
        medication = medications.save(new Medication(patient.current().patientId(), "Aspirin", "75 mg", null));
        schedule = schedules.save(new MedicationSchedule(medication.getId(), LocalTime.of(8, 0), EnumSet.allOf(DayOfWeek.class)));
    }

    static String checkIn(UUID id, Instant at, boolean chestPain, int pain) {
        return """
                {"id":"%s","checkedInAt":"%s","pain":%d,"breathlessness":"NONE","fatigue":"NONE","chestPain":%s}
                """.formatted(id, at, pain, chestPain);
    }

    ResultActions push(Account who, String body) throws Exception {
        return mvc.perform(post("/api/v1/sync/push").header("Authorization", accounts.bearer(who))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions pull(Account who, String since) throws Exception {
        var req = get("/api/v1/sync/pull").header("Authorization", accounts.bearer(who));
        return mvc.perform(since == null ? req : req.param("since", since));
    }

    // ---- push ----

    @Test
    void pushStoresValidItemsAndRejectsInvalidOnesIndividually() throws Exception {
        UUID good = UUID.randomUUID();
        UUID badPain = UUID.randomUUID();
        UUID dose = UUID.randomUUID();
        UUID foreignDose = UUID.randomUUID();
        Instant at = Instant.now().minus(Duration.ofHours(5));
        String body = """
                {"checkIns":[%s,%s],
                 "medicationLogs":[{"id":"%s","medicationScheduleId":"%s","scheduledFor":"%s","taken":true,"loggedAt":"%s"},
                                   {"id":"%s","medicationScheduleId":"%s","scheduledFor":"%s","taken":true,"loggedAt":"%s"}]}
                """.formatted(checkIn(good, at, false, 2), checkIn(badPain, at, false, 11),
                dose, schedule.getId(), at, at, foreignDose, UUID.randomUUID(), at, at);

        push(patient, body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted", hasSize(2)))
                .andExpect(jsonPath("$.accepted[?(@ == '%s')]".formatted(good)).exists())
                .andExpect(jsonPath("$.accepted[?(@ == '%s')]".formatted(dose)).exists())
                .andExpect(jsonPath("$.rejected", hasSize(2)))
                .andExpect(jsonPath("$.rejected[?(@.id == '%s')].reason".formatted(badPain)).value(hasItem(containsString("pain"))))
                .andExpect(jsonPath("$.rejected[?(@.id == '%s')].reason".formatted(foreignDose)).value(hasItem(containsString("not found"))))
                .andExpect(jsonPath("$.serverTime").exists());

        assertThat(checkIns.findById(good)).isPresent();
        assertThat(checkIns.findById(badPain)).isEmpty();
    }

    @Test
    void pushingTheSameBatchAgainAcceptsTheSameIdsWithoutDuplicates() throws Exception {
        UUID id = UUID.randomUUID();
        String body = "{\"checkIns\":[" + checkIn(id, Instant.now(), true, 5) + "]}";

        push(patient, body).andExpect(jsonPath("$.accepted[0]").value(id.toString()));
        push(patient, body).andExpect(jsonPath("$.accepted[0]").value(id.toString()))
                .andExpect(jsonPath("$.rejected", hasSize(0)));

        assertThat(alerts.findByPatientIdAndStatusAndDeletedAtIsNull(patient.current().patientId(), AlertStatus.OPEN))
                .as("the emergency check-in raised exactly one alert")
                .extracting(a -> a.getType()).containsExactly(AlertType.EMERGENCY_ANSWER);
    }

    @Test
    void pushedCheckInsAreEvaluatedOldestFirst() throws Exception {
        Instant now = Instant.now();
        // sent newest first: the worsening trend is still detected
        String items = IntStream.of(0, 1, 2, 3)
                .mapToObj(d -> checkIn(UUID.randomUUID(), now.minus(Duration.ofDays(d)), false, 6 - d))
                .collect(Collectors.joining(","));

        push(patient, "{\"checkIns\":[" + items + "]}").andExpect(jsonPath("$.accepted", hasSize(4)));

        assertThat(alerts.findByPatientIdAndStatusAndDeletedAtIsNull(patient.current().patientId(), AlertStatus.OPEN))
                .extracting(a -> a.getType()).containsExactly(AlertType.WORSENING_TREND);
    }

    @Test
    void pushRejectsItemsWithoutId() throws Exception {
        push(patient, "{\"exerciseSessions\":[{\"exerciseId\":\"%s\",\"startedAt\":\"%s\",\"completed\":true,\"safetyCheckPassed\":true}]}"
                .formatted(UUID.randomUUID(), Instant.now()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejected[0].id").doesNotExist())
                .andExpect(jsonPath("$.rejected[0].reason").value(containsString("id")));
    }

    @Test
    void emptyPushIsFine() throws Exception {
        push(patient, "{}").andExpect(status().isOk()).andExpect(jsonPath("$.accepted", hasSize(0)));
    }

    @Test
    void tooManyItemsIsABadRequest() throws Exception {
        String items = IntStream.range(0, 501).mapToObj(i -> checkIn(UUID.randomUUID(), Instant.now(), false, 1))
                .collect(Collectors.joining(","));
        push(patient, "{\"checkIns\":[" + items + "]}").andExpect(status().isBadRequest());
    }

    @Test
    void onlyPatientsCanPush() throws Exception {
        push(family, "{}").andExpect(status().isForbidden());
        push(clinician, "{}").andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/sync/push").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // ---- pull ----

    @Test
    void firstPullIsASnapshotOfProfilePlanAndHistory() throws Exception {
        Exercise walking = exercises.save(new Exercise("Walking", 10));
        plans.save(new ExercisePlan(patient.current().patientId(), walking.getId(), 5));
        push(patient, "{\"checkIns\":[" + checkIn(UUID.randomUUID(), Instant.now(), true, 4) + "]}");

        pull(patient, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changes.patients[0].id").value(patient.current().patientId().toString()))
                .andExpect(jsonPath("$.changes.patients[0].displayName").value("Patient"))
                .andExpect(jsonPath("$.changes.patients[0].assignedClinicianName").value("Dr. Test"))
                .andExpect(jsonPath("$.changes.medications[0].name").value("Aspirin"))
                .andExpect(jsonPath("$.changes.medicationSchedules[0].timeOfDay").value("08:00"))
                .andExpect(jsonPath("$.changes.exercisePlans[0].title.en").value("Walking"))
                .andExpect(jsonPath("$.changes.exercisePlans[0].safetyQuestions").isArray())
                .andExpect(jsonPath("$.changes.checkIns", hasSize(1)))
                .andExpect(jsonPath("$.changes.alerts[0].type").value("EMERGENCY_ANSWER"))
                .andExpect(jsonPath("$.changes.alerts[0].patientName").value("Patient"))
                .andExpect(jsonPath("$.changes.alerts[0].readAt").doesNotExist());
    }

    @Test
    void incrementalPullReturnsOnlyRowsChangedSinceTheWatermarkIncludingDeletes() throws Exception {
        em.flush();
        // pretend everything so far was synced long ago
        backdate("medication", "medication_schedule", "patient");
        String since = Instant.now().minus(Duration.ofMinutes(10)).toString();

        UUID fresh = UUID.randomUUID();
        push(patient, "{\"checkIns\":[" + checkIn(fresh, Instant.now(), false, 1) + "]}");
        medication.softDelete(Instant.now());
        em.flush();

        pull(patient, since)
                .andExpect(jsonPath("$.changes.patients", hasSize(0)))
                .andExpect(jsonPath("$.changes.medicationSchedules", hasSize(0)))
                .andExpect(jsonPath("$.changes.checkIns[0].id").value(fresh.toString()))
                .andExpect(jsonPath("$.changes.medications[0].id").value(medication.getId().toString()))
                .andExpect(jsonPath("$.changes.medications[0].deletedAt").isNotEmpty());
    }

    @Test
    void snapshotLeavesOutDeletedRows() throws Exception {
        medication.softDelete(Instant.now());
        em.flush();

        pull(patient, null).andExpect(jsonPath("$.changes.medications", hasSize(0)));
    }

    @Test
    void serverTimeIsTheNextWatermark() throws Exception {
        String first = pull(patient, null).andReturn().getResponse().getContentAsString();
        String serverTime = JsonPath.read(first, "$.serverTime");

        pull(patient, serverTime)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changes.checkIns", hasSize(0)));
    }

    @Test
    void familyPullContainsOnlyTheLinkedPatientsAlertsAndTheirReadState() throws Exception {
        push(patient, "{\"checkIns\":[" + checkIn(UUID.randomUUID(), Instant.now(), true, 4) + "]}");
        String alertId = JsonPath.read(pull(family, null).andReturn().getResponse().getContentAsString(),
                "$.changes.alerts[0].id");
        mvc.perform(patch("/api/v1/me/alerts/" + alertId + "/read").header("Authorization", accounts.bearer(family)));

        pull(family, Instant.now().minus(Duration.ofMinutes(1)).toString())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changes.alerts[0].id").value(alertId))
                .andExpect(jsonPath("$.changes.alerts[0].readAt").isNotEmpty())
                .andExpect(jsonPath("$.changes.patients", hasSize(0)))
                .andExpect(jsonPath("$.changes.medications", hasSize(0)))
                .andExpect(jsonPath("$.changes.checkIns", hasSize(0)));
    }

    @Test
    void familyMemberWithoutAlertsGetsNothing() throws Exception {
        Account muted = accounts.family(patient, false);
        push(patient, "{\"checkIns\":[" + checkIn(UUID.randomUUID(), Instant.now(), true, 4) + "]}");

        pull(muted, null).andExpect(jsonPath("$.changes.alerts", hasSize(0)));
    }

    @Test
    void patientsDoNotReceiveOtherPatientsData() throws Exception {
        Account other = accounts.patient(accounts.clinicWithAlertDefaults(), null);
        push(other, "{\"checkIns\":[" + checkIn(UUID.randomUUID(), Instant.now(), true, 4) + "]}");

        pull(patient, null)
                .andExpect(jsonPath("$.changes.checkIns", hasSize(0)))
                .andExpect(jsonPath("$.changes.alerts", hasSize(0)));
    }

    @Test
    void cliniciansCannotPullAndABadWatermarkIsRejected() throws Exception {
        pull(clinician, null).andExpect(status().isForbidden());
        pull(patient, "yesterday").andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/sync/pull")).andExpect(status().isUnauthorized());
    }

    private void backdate(String... tables) {
        for (String t : tables) {
            jdbc.update("update " + t + " set updated_at = now() - interval '1 day'");
        }
        em.clear();
        medication = medications.findById(medication.getId()).orElseThrow();
    }
}
