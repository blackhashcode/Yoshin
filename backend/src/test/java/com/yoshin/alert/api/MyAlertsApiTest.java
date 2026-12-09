package com.yoshin.alert.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yoshin.alert.domain.Alert;
import com.yoshin.alert.repository.AlertRecipientRepository;
import com.yoshin.alert.service.AlertEngine;
import com.yoshin.alert.service.rules.RuleTrigger;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.patient.repository.PatientRepository;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** FR-9 in-app delivery: GET /me/alerts and PATCH /me/alerts/{id}/read. */
@ApiIntegrationTest
class MyAlertsApiTest {

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;
    @Autowired AlertEngine engine;
    @Autowired PatientRepository patients;
    @Autowired CheckInRepository checkIns;
    @Autowired AlertRecipientRepository recipients;

    Clinic clinic;
    Account patient;
    Account family;
    Alert alert;

    @BeforeEach
    void setUp() {
        clinic = accounts.clinicWithAlertDefaults();
        patient = accounts.patient(clinic, accounts.clinician(clinic));
        family = accounts.family(patient, true);
        alert = raiseEmergencyAlert(patient);
    }

    Alert raiseEmergencyAlert(Account who) {
        UUID patientId = who.current().patientId();
        CheckIn c = checkIns.save(CheckIn.builder(UUID.randomUUID(), patientId, Instant.now()).chestPain(true).build());
        return engine.evaluate(patients.findById(patientId).orElseThrow(), RuleTrigger.CHECK_IN, c).raised().getFirst();
    }

    @Test
    void patientSeesTheirAlertAndFetchingMarksItDelivered() throws Exception {
        mvc.perform(get("/api/v1/me/alerts").header("Authorization", accounts.bearer(patient)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].alert.id").value(alert.getId().toString()))
                .andExpect(jsonPath("$.content[0].alert.type").value("EMERGENCY_ANSWER"))
                .andExpect(jsonPath("$.content[0].readAt").doesNotExist());

        assertThat(recipients.findByAlertIdAndUserId(alert.getId(), patient.user().getId()).orElseThrow()
                .getDeliveredAt()).isNotNull();
    }

    @Test
    void linkedFamilyMemberSeesThePatientsAlert() throws Exception {
        mvc.perform(get("/api/v1/me/alerts").header("Authorization", accounts.bearer(family)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].alert.patientId").value(patient.current().patientId().toString()));
    }

    @Test
    void familyMemberWhoStoppedReceivingAlertsNoLongerSeesThem() throws Exception {
        Account unlinked = accounts.family(patient, false);

        mvc.perform(get("/api/v1/me/alerts").header("Authorization", accounts.bearer(unlinked)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void patientsDoNotSeeEachOthersAlerts() throws Exception {
        Account other = accounts.patient(clinic, null);
        raiseEmergencyAlert(other);

        mvc.perform(get("/api/v1/me/alerts").header("Authorization", accounts.bearer(patient)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].alert.id").value(alert.getId().toString()));
    }

    @Test
    void markingReadIsIdempotentAndShowsInTheInbox() throws Exception {
        String url = "/api/v1/me/alerts/" + alert.getId() + "/read";
        mvc.perform(patch(url).header("Authorization", accounts.bearer(patient))).andExpect(status().isNoContent());
        mvc.perform(patch(url).header("Authorization", accounts.bearer(patient))).andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/me/alerts").header("Authorization", accounts.bearer(patient)))
                .andExpect(jsonPath("$.content[0].readAt").isNotEmpty());
    }

    @Test
    void markingSomeoneElsesAlertIsNotFound() throws Exception {
        Account other = accounts.patient(clinic, null);

        mvc.perform(patch("/api/v1/me/alerts/" + alert.getId() + "/read").header("Authorization", accounts.bearer(other)))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/v1/me/alerts/" + UUID.randomUUID() + "/read").header("Authorization", accounts.bearer(patient)))
                .andExpect(status().isNotFound());
    }

    @Test
    void cliniciansUseTheDashboardEndpointsInstead() throws Exception {
        Account clinician = accounts.clinician(clinic);
        mvc.perform(get("/api/v1/me/alerts").header("Authorization", accounts.bearer(clinician)))
                .andExpect(status().isForbidden());
    }
}
