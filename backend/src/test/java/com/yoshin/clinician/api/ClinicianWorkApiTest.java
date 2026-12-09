package com.yoshin.clinician.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.yoshin.alert.service.AlertEngine;
import com.yoshin.alert.service.rules.RuleTrigger;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.repository.PatientRepository;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Notes, tasks (FR-12) and the dashboard summary. */
@ApiIntegrationTest
class ClinicianWorkApiTest {

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;
    @Autowired PatientRepository patients;
    @Autowired CheckInRepository checkIns;
    @Autowired AlertEngine engine;

    Clinic clinic;
    Account clinician;
    Account otherClinician;
    Account patient;

    @BeforeEach
    void setUp() {
        clinic = accounts.clinicWithAlertDefaults();
        clinician = accounts.clinician(clinic);
        otherClinician = accounts.clinician(clinic);
        patient = accounts.patient(clinic, clinician);
    }

    ResultActions as(Account who, MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", accounts.bearer(who)));
    }

    ResultActions asJson(Account who, MockHttpServletRequestBuilder req, String body) throws Exception {
        return as(who, req.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    String today() {
        return LocalDate.now(ZoneOffset.UTC).toString();
    }

    // ---- notes ----

    @Test
    void notesAreAddedAndListedNewestFirst() throws Exception {
        String url = "/api/v1/patients/" + patient.current().patientId() + "/notes";
        asJson(clinician, post(url), "{\"body\":\"First\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clinicianName").value("Dr. Test"))
                .andExpect(jsonPath("$.clinicianId").value(clinician.current().clinicianId().toString()));
        asJson(clinician, post(url), "{\"body\":\"Second\"}");

        as(clinician, get(url))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].body").value("Second"));
    }

    @Test
    void notesAreValidatedAndScopedToMyPatients() throws Exception {
        String url = "/api/v1/patients/" + patient.current().patientId() + "/notes";
        asJson(clinician, post(url), "{\"body\":\"  \"}").andExpect(status().isBadRequest());
        asJson(clinician, post(url), "{\"body\":\"" + "x".repeat(4001) + "\"}").andExpect(status().isBadRequest());
        as(otherClinician, get(url)).andExpect(status().isForbidden());
        asJson(otherClinician, post(url), "{\"body\":\"Hi\"}").andExpect(status().isForbidden());
    }

    // ---- tasks ----

    @Test
    void tasksAreCreatedListedAndCompleted() throws Exception {
        String json = asJson(clinician, post("/api/v1/tasks"), """
                {"patientId":"%s","title":"Call about missed doses","dueDate":"%s"}"""
                .formatted(patient.current().patientId(), today()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.patientName").value("Patient"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.overdue").value(false))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(json, "$.id");

        as(clinician, get("/api/v1/tasks").param("status", "OPEN"))
                .andExpect(jsonPath("$.content", hasSize(1)));

        asJson(clinician, patch("/api/v1/tasks/" + id), "{\"status\":\"DONE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.completedAt").isNotEmpty())
                .andExpect(jsonPath("$.title").value("Call about missed doses"));
        asJson(clinician, patch("/api/v1/tasks/" + id), "{\"status\":\"OPEN\",\"title\":\"Call again\"}")
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.completedAt").doesNotExist())
                .andExpect(jsonPath("$.title").value("Call again"));
    }

    @Test
    void overdueTasksAreFlaggedAndSortedFirst() throws Exception {
        String yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1).toString();
        asJson(clinician, post("/api/v1/tasks"), "{\"patientId\":\"%s\",\"title\":\"Later\",\"dueDate\":\"%s\"}"
                .formatted(patient.current().patientId(), LocalDate.now(ZoneOffset.UTC).plusDays(3)));
        asJson(clinician, post("/api/v1/tasks"), "{\"patientId\":\"%s\",\"title\":\"Late\",\"dueDate\":\"%s\"}"
                .formatted(patient.current().patientId(), yesterday));

        as(clinician, get("/api/v1/tasks"))
                .andExpect(jsonPath("$.content[0].title").value("Late"))
                .andExpect(jsonPath("$.content[0].overdue").value(true))
                .andExpect(jsonPath("$.content[1].overdue").value(false));
    }

    @Test
    void tasksAreOnlyForMyPatientsAndOnlyVisibleToMe() throws Exception {
        Account notMine = accounts.patient(clinic, otherClinician);
        asJson(clinician, post("/api/v1/tasks"), "{\"patientId\":\"%s\",\"title\":\"X\",\"dueDate\":\"%s\"}"
                .formatted(notMine.current().patientId(), today()))
                .andExpect(status().isForbidden());

        String id = JsonPath.read(asJson(clinician, post("/api/v1/tasks"),
                "{\"patientId\":\"%s\",\"title\":\"Mine\",\"dueDate\":\"%s\"}".formatted(patient.current().patientId(), today()))
                .andReturn().getResponse().getContentAsString(), "$.id");

        as(otherClinician, get("/api/v1/tasks")).andExpect(jsonPath("$.totalElements").value(0));
        asJson(otherClinician, patch("/api/v1/tasks/" + id), "{\"status\":\"DONE\"}").andExpect(status().isNotFound());
    }

    @Test
    void tasksAreValidated() throws Exception {
        asJson(clinician, post("/api/v1/tasks"), "{\"patientId\":\"%s\",\"title\":\"\"}".formatted(patient.current().patientId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)));
    }

    // ---- dashboard ----

    @Test
    void summaryCountsMyPatientsCheckInsAlertsAndTasks() throws Exception {
        Account high = accounts.patient(clinic, clinician);
        Account notMine = accounts.patient(clinic, otherClinician);
        checkIns.save(CheckIn.builder(UUID.randomUUID(), patient.current().patientId(), Instant.now()).build());
        checkIns.save(CheckIn.builder(UUID.randomUUID(), notMine.current().patientId(), Instant.now()).build());
        Patient h = patients.findById(high.current().patientId()).orElseThrow();
        CheckIn old = checkIns.save(CheckIn.builder(UUID.randomUUID(), h.getId(), Instant.now().minus(Duration.ofDays(3)))
                .chestPain(true).build());
        engine.evaluate(h, RuleTrigger.CHECK_IN, old);
        asJson(clinician, post("/api/v1/tasks"), "{\"patientId\":\"%s\",\"title\":\"Late\",\"dueDate\":\"%s\"}"
                .formatted(patient.current().patientId(), LocalDate.now(ZoneOffset.UTC).minusDays(2)));

        as(clinician, get("/api/v1/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patients").value(2))
                .andExpect(jsonPath("$.byRisk.HIGH").value(1))
                .andExpect(jsonPath("$.byRisk.STABLE").value(1))
                .andExpect(jsonPath("$.byRisk.WATCH").value(0))
                .andExpect(jsonPath("$.checkedInToday").value(1))
                .andExpect(jsonPath("$.missedToday").value(1))
                .andExpect(jsonPath("$.checkInRateToday").value(0.5))
                .andExpect(jsonPath("$.openAlerts.HIGH").value(1))
                .andExpect(jsonPath("$.openTasks").value(1))
                .andExpect(jsonPath("$.overdueTasks").value(1));
        assertThat(patients.findById(h.getId()).orElseThrow().getRiskLevel()).isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void summaryForAClinicianWithoutPatients() throws Exception {
        Account lonely = accounts.clinician(clinic);
        as(lonely, get("/api/v1/dashboard/summary"))
                .andExpect(jsonPath("$.patients").value(0))
                .andExpect(jsonPath("$.checkInRateToday").doesNotExist())
                .andExpect(jsonPath("$.missedToday").value(0));
    }
}
