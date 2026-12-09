package com.yoshin.alert.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yoshin.alert.domain.Alert;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.alert.service.AlertEngine;
import com.yoshin.alert.service.rules.RuleTrigger;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.repository.PatientRepository;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-15: GET /alerts and PATCH /alerts/{id}. */
@ApiIntegrationTest
class ClinicianAlertApiTest {

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;
    @Autowired AlertEngine engine;
    @Autowired PatientRepository patients;
    @Autowired CheckInRepository checkIns;
    @Autowired AlertRepository alerts;

    Clinic clinic;
    Account clinician;
    Account otherClinician;
    Account patient;
    Alert emergency;
    Alert vital;

    @BeforeEach
    void setUp() {
        clinic = accounts.clinicWithAlertDefaults();
        clinician = accounts.clinician(clinic);
        otherClinician = accounts.clinician(clinic);
        patient = accounts.patient(clinic, clinician);
        emergency = raise(patient, CheckIn.builder(UUID.randomUUID(), patient.current().patientId(), Instant.now()).chestPain(true));
        vital = raise(patient, CheckIn.builder(UUID.randomUUID(), patient.current().patientId(), Instant.now()).systolic(175));
    }

    Alert raise(Account who, CheckIn.Builder builder) {
        CheckIn c = checkIns.save(builder.build());
        return engine.evaluate(patients.findById(who.current().patientId()).orElseThrow(), RuleTrigger.CHECK_IN, c)
                .raised().getFirst();
    }

    ResultActions update(Account who, UUID alertId, String body) throws Exception {
        return mvc.perform(patch("/api/v1/alerts/" + alertId).header("Authorization", accounts.bearer(who))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    RiskLevel risk() {
        return patients.findById(patient.current().patientId()).orElseThrow().getRiskLevel();
    }

    @Test
    void listsAlertsOfMyPatientsWithNamesAndFilters() throws Exception {
        Account notMine = accounts.patient(clinic, otherClinician);
        raise(notMine, CheckIn.builder(UUID.randomUUID(), notMine.current().patientId(), Instant.now()).chestPain(true));

        mvc.perform(get("/api/v1/alerts").header("Authorization", accounts.bearer(clinician)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].patientName").value("Patient"));
        mvc.perform(get("/api/v1/alerts").param("severity", "HIGH").header("Authorization", accounts.bearer(clinician)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].alert.id").value(emergency.getId().toString()));
        mvc.perform(get("/api/v1/alerts").param("status", "RESOLVED").header("Authorization", accounts.bearer(clinician)))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/alerts").param("patientId", patient.current().patientId().toString())
                        .header("Authorization", accounts.bearer(clinician)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void filteringByAnotherCliniciansPatientIsForbidden() throws Exception {
        mvc.perform(get("/api/v1/alerts").param("patientId", patient.current().patientId().toString())
                        .header("Authorization", accounts.bearer(otherClinician)))
                .andExpect(status().isForbidden());
    }

    @Test
    void acknowledgingAndResolvingLowerTheRiskLevel() throws Exception {
        assertThat(risk()).isEqualTo(RiskLevel.HIGH);

        update(clinician, emergency.getId(), "{\"status\":\"ACKNOWLEDGED\",\"note\":\"Calling now\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alert.status").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.alert.acknowledgedAt").isNotEmpty())
                .andExpect(jsonPath("$.alert.resolutionNote").value("Calling now"));
        assertThat(risk()).as("only OPEN alerts count").isEqualTo(RiskLevel.WATCH);

        update(clinician, vital.getId(), "{\"status\":\"RESOLVED\",\"note\":\"BP normal on recheck\"}")
                .andExpect(jsonPath("$.alert.status").value("RESOLVED"))
                .andExpect(jsonPath("$.alert.acknowledgedAt").isNotEmpty())
                .andExpect(jsonPath("$.alert.resolvedAt").isNotEmpty());
        assertThat(risk()).isEqualTo(RiskLevel.STABLE);

        Alert stored = alerts.findById(vital.getId()).orElseThrow();
        assertThat(stored.getResolvedBy()).isEqualTo(clinician.current().clinicianId());
    }

    @Test
    void transitionsThatAreNotAllowedAreConflicts() throws Exception {
        update(clinician, vital.getId(), "{\"status\":\"RESOLVED\"}").andExpect(status().isOk());
        update(clinician, vital.getId(), "{\"status\":\"RESOLVED\"}").andExpect(status().isConflict());
        update(clinician, vital.getId(), "{\"status\":\"ACKNOWLEDGED\"}").andExpect(status().isConflict());
    }

    @Test
    void invalidStatusIsABadRequest() throws Exception {
        update(clinician, vital.getId(), "{\"status\":\"OPEN\"}").andExpect(status().isBadRequest());
        update(clinician, vital.getId(), "{}").andExpect(status().isBadRequest());
    }

    @Test
    void anotherCliniciansAlertIsForbiddenAndUnknownIsNotFound() throws Exception {
        update(otherClinician, vital.getId(), "{\"status\":\"RESOLVED\"}").andExpect(status().isForbidden());
        update(clinician, UUID.randomUUID(), "{\"status\":\"RESOLVED\"}").andExpect(status().isNotFound());
        assertThat(alerts.findById(vital.getId()).orElseThrow().getStatus()).isEqualTo(AlertStatus.OPEN);
    }
}
