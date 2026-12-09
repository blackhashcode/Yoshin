package com.yoshin.checkin.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yoshin.alert.domain.Alert;
import com.yoshin.alert.domain.AlertRecipient;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.repository.AlertRecipientRepository;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.repository.PatientRepository;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Full flow: check-in → rules → alert + recipients → patient risk level. */
@ApiIntegrationTest
class CheckInFlowApiTest {

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;
    @Autowired PatientRepository patients;
    @Autowired CheckInRepository checkIns;
    @Autowired AlertRepository alerts;
    @Autowired AlertRecipientRepository recipients;

    Account clinician;
    Account patient;
    Account family;
    Account familyNoAlerts;

    @BeforeEach
    void setUp() {
        Clinic clinic = accounts.clinicWithAlertDefaults();
        clinician = accounts.clinician(clinic);
        patient = accounts.patient(clinic, clinician);
        family = accounts.family(patient, true);
        familyNoAlerts = accounts.family(patient, false);
    }

    static String checkIn(UUID id, Instant at, int pain, String breathlessness, Integer systolic, boolean chestPain) {
        return """
                {"id":"%s","checkedInAt":"%s","pain":%d,"breathlessness":"%s","fatigue":"NONE",
                 "heartRate":78,"systolic":%s,"diastolic":80,"chestPain":%s}
                """.formatted(id, at, pain, breathlessness, systolic, chestPain);
    }

    ResultActions submit(Account who, String body) throws Exception {
        return mvc.perform(post("/api/v1/me/check-ins").header("Authorization", accounts.bearer(who))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    RiskLevel risk() {
        return patients.findById(patient.current().patientId()).orElseThrow().getRiskLevel();
    }

    @Test
    void normalCheckInRaisesNoAlertAndPatientStaysStable() throws Exception {
        submit(patient, checkIn(UUID.randomUUID(), Instant.now(), 2, "NONE", 125, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.checkIn.emergencyFlag").value(false))
                .andExpect(jsonPath("$.alertsRaised", hasSize(0)))
                .andExpect(jsonPath("$.riskLevel").value("STABLE"));

        assertThat(risk()).isEqualTo(RiskLevel.STABLE);
    }

    @Test
    void outOfRangeVitalRaisesWatchAlertForPatientClinicianAndFamily() throws Exception {
        UUID id = UUID.randomUUID();

        submit(patient, checkIn(id, Instant.now(), 2, "NONE", 172, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alertsRaised", hasSize(1)))
                .andExpect(jsonPath("$.alertsRaised[0].type").value("VITAL_OUT_OF_RANGE"))
                .andExpect(jsonPath("$.alertsRaised[0].severity").value("WATCH"))
                .andExpect(jsonPath("$.alertsRaised[0].sourceCheckInId").value(id.toString()))
                .andExpect(jsonPath("$.alertsRaised[0].details.violations[0].vital").value("systolic"))
                .andExpect(jsonPath("$.alertsRaised[0].details.violations[0].value").value(172))
                .andExpect(jsonPath("$.riskLevel").value("WATCH"));

        Alert alert = alerts.findBySourceCheckInIdAndDeletedAtIsNull(id).getFirst();
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.OPEN);
        assertThat(recipients.findByAlertId(alert.getId())).extracting(AlertRecipient::getUserId)
                .containsExactlyInAnyOrder(patient.user().getId(), clinician.user().getId(), family.user().getId());
        assertThat(risk()).isEqualTo(RiskLevel.WATCH);
    }

    @Test
    void emergencyAnswerRaisesHighAlertAndPatientBecomesHigh() throws Exception {
        submit(patient, checkIn(UUID.randomUUID(), Instant.now(), 6, "NONE", 120, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.checkIn.emergencyFlag").value(true))
                .andExpect(jsonPath("$.alertsRaised[0].type").value("EMERGENCY_ANSWER"))
                .andExpect(jsonPath("$.alertsRaised[0].severity").value("HIGH"))
                .andExpect(jsonPath("$.riskLevel").value("HIGH"));

        assertThat(risk()).isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void oneCheckInCanRaiseSeveralAlerts() throws Exception {
        submit(patient, checkIn(UUID.randomUUID(), Instant.now(), 6, "SEVERE", 85, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alertsRaised", hasSize(2)))
                .andExpect(jsonPath("$.riskLevel").value("HIGH"));
    }

    @Test
    void worseningTrendOverFourDaysRaisesOneAlertWhileItIsActive() throws Exception {
        Instant now = Instant.now();
        for (int day = 3; day >= 0; day--) {
            submit(patient, checkIn(UUID.randomUUID(), now.minus(Duration.ofDays(day)), 5 - day, "NONE", 120, false))
                    .andExpect(status().isCreated());
        }
        // a fifth worse day: the open WORSENING_TREND alert is not duplicated
        submit(patient, checkIn(UUID.randomUUID(), now.plusSeconds(60), 3, "NONE", 120, false));

        List<Alert> open = alerts.findByPatientIdAndStatusAndDeletedAtIsNull(patient.current().patientId(), AlertStatus.OPEN);
        assertThat(open).extracting(a -> a.getType().name()).containsExactly("WORSENING_TREND");
        assertThat(risk()).isEqualTo(RiskLevel.WATCH);
    }

    @Test
    void resendingTheSameCheckInIsIdempotent() throws Exception {
        UUID id = UUID.randomUUID();
        String body = checkIn(id, Instant.now(), 2, "NONE", 172, false);
        submit(patient, body).andExpect(status().isCreated());

        submit(patient, body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkIn.id").value(id.toString()))
                .andExpect(jsonPath("$.alertsRaised", hasSize(1)));

        assertThat(checkIns.findByPatientIdAndDeletedAtIsNull(patient.current().patientId(),
                org.springframework.data.domain.Pageable.unpaged()).getTotalElements()).isEqualTo(1);
        assertThat(alerts.findByPatientIdAndStatusAndDeletedAtIsNull(patient.current().patientId(), AlertStatus.OPEN))
                .hasSize(1);
    }

    @Test
    void reusingAnotherPatientsIdIsAConflict() throws Exception {
        Account other = accounts.patient(accounts.clinicWithAlertDefaults(), null);
        UUID id = UUID.randomUUID();
        submit(other, checkIn(id, Instant.now(), 2, "NONE", 120, false)).andExpect(status().isCreated());

        submit(patient, checkIn(id, Instant.now(), 2, "NONE", 120, false))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void offlineCheckInFromYesterdayIsAccepted() throws Exception {
        submit(patient, checkIn(UUID.randomUUID(), Instant.now().minus(Duration.ofDays(1)), 2, "NONE", 120, false))
                .andExpect(status().isCreated());
    }

    @Test
    void checkInInTheFutureIsRejected() throws Exception {
        submit(patient, checkIn(UUID.randomUUID(), Instant.now().plus(Duration.ofHours(1)), 2, "NONE", 120, false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("future")));
    }

    @Test
    void invalidAnswersAreRejectedWithFieldErrors() throws Exception {
        submit(patient, """
                {"id":"%s","checkedInAt":"%s","pain":11,"breathlessness":"NONE","fatigue":"NONE","chestPain":false}
                """.formatted(UUID.randomUUID(), Instant.now()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("pain"));
    }

    @Test
    void historyIsNewestFirstAndOnlyTheirOwn() throws Exception {
        Account other = accounts.patient(accounts.clinicWithAlertDefaults(), null);
        submit(other, checkIn(UUID.randomUUID(), Instant.now(), 1, "NONE", 120, false));
        UUID older = UUID.randomUUID();
        UUID newer = UUID.randomUUID();
        submit(patient, checkIn(older, Instant.now().minus(Duration.ofDays(2)), 1, "NONE", 120, false));
        submit(patient, checkIn(newer, Instant.now(), 1, "NONE", 120, false));

        mvc.perform(get("/api/v1/me/check-ins").header("Authorization", accounts.bearer(patient)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(newer.toString()))
                .andExpect(jsonPath("$.content[1].id").value(older.toString()));
    }

    @Test
    void sortingByAnUnknownFieldIsABadRequest() throws Exception {
        mvc.perform(get("/api/v1/me/check-ins?sort=password").header("Authorization", accounts.bearer(patient)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyPatientsCanSubmitCheckIns() throws Exception {
        String body = checkIn(UUID.randomUUID(), Instant.now(), 2, "NONE", 120, false);
        submit(clinician, body).andExpect(status().isForbidden());
        submit(family, body).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/me/check-ins").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void familyMemberWhoDoesNotReceiveAlertsIsNotARecipient() throws Exception {
        UUID id = UUID.randomUUID();
        submit(patient, checkIn(id, Instant.now(), 2, "NONE", 172, false));

        Alert alert = alerts.findBySourceCheckInIdAndDeletedAtIsNull(id).getFirst();
        assertThat(recipients.findByAlertId(alert.getId())).extracting(AlertRecipient::getUserId)
                .doesNotContain(familyNoAlerts.user().getId());
    }
}
