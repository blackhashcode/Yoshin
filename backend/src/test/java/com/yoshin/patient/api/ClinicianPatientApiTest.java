package com.yoshin.patient.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.patient.domain.Medication;
import com.yoshin.patient.domain.MedicationLog;
import com.yoshin.patient.domain.MedicationSchedule;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.repository.MedicationLogRepository;
import com.yoshin.patient.repository.MedicationRepository;
import com.yoshin.patient.repository.MedicationScheduleRepository;
import com.yoshin.patient.repository.PatientRepository;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import jakarta.persistence.EntityManager;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@ApiIntegrationTest
class ClinicianPatientApiTest {

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;
    @Autowired PatientRepository patients;
    @Autowired CheckInRepository checkIns;
    @Autowired MedicationRepository medications;
    @Autowired MedicationScheduleRepository schedules;
    @Autowired MedicationLogRepository logs;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;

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

    Account patientWith(RiskLevel risk, String name, Instant lastCheckIn) {
        Account a = accounts.patient(clinic, clinician);
        Patient p = patients.findById(a.current().patientId()).orElseThrow();
        p.setRiskLevel(risk);
        a.user().setDisplayName(name);
        if (lastCheckIn != null) {
            checkIns.save(CheckIn.builder(UUID.randomUUID(), p.getId(), lastCheckIn).build());
        }
        return a;
    }

    // ---- list ----

    @Test
    void listIsSortedByRiskThenLongestSinceLastCheckIn() throws Exception {
        patients.findById(patient.current().patientId()).orElseThrow(); // STABLE, never checked in
        Account watch = patientWith(RiskLevel.WATCH, "Watch", Instant.now());
        Account highRecent = patientWith(RiskLevel.HIGH, "High recent", Instant.now().minus(Duration.ofHours(1)));
        Account highOld = patientWith(RiskLevel.HIGH, "High old", Instant.now().minus(Duration.ofDays(3)));
        accounts.patient(clinic, otherClinician); // not mine

        as(clinician, get("/api/v1/patients"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].id").value(highOld.current().patientId().toString()))
                .andExpect(jsonPath("$.content[1].id").value(highRecent.current().patientId().toString()))
                .andExpect(jsonPath("$.content[2].id").value(watch.current().patientId().toString()))
                .andExpect(jsonPath("$.content[3].id").value(patient.current().patientId().toString()))
                .andExpect(jsonPath("$.content[3].lastCheckInAt").doesNotExist())
                .andExpect(jsonPath("$.content[0].displayName").value("High old"));
    }

    @Test
    void listFiltersByRiskAndSearchesNamePhoneAndId() throws Exception {
        Account amina = patientWith(RiskLevel.WATCH, "Amina Begum", null);
        patientWith(RiskLevel.HIGH, "Karim Ali", null);

        as(clinician, get("/api/v1/patients").param("risk", "WATCH"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(amina.current().patientId().toString()));
        as(clinician, get("/api/v1/patients").param("q", "begum"))
                .andExpect(jsonPath("$.content[0].displayName").value("Amina Begum"));
        as(clinician, get("/api/v1/patients").param("q", amina.phone().substring(5)))
                .andExpect(jsonPath("$.content[0].displayName").value("Amina Begum"));
        as(clinician, get("/api/v1/patients").param("q", amina.current().patientId().toString().substring(0, 8)))
                .andExpect(jsonPath("$.content[0].displayName").value("Amina Begum"));
        as(clinician, get("/api/v1/patients").param("q", "nobody-like-this"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void listSupportsWhitelistedSortsAndPaging() throws Exception {
        patientWith(RiskLevel.STABLE, "Zed", null);
        patientWith(RiskLevel.STABLE, "Abe", null);

        as(clinician, get("/api/v1/patients").param("sort", "name,asc").param("size", "2"))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].displayName").value("Abe"))
                .andExpect(jsonPath("$.totalPages").value(2));
        as(clinician, get("/api/v1/patients").param("sort", "passwordHash"))
                .andExpect(status().isBadRequest());
    }

    // ---- register ----

    @Test
    void registeringCreatesALoginWithAOneTimePinAssignedToMe() throws Exception {
        String body = """
                {"displayName":"Karim Ali","phone":"+8801799999001","preferredLanguage":"BN","surgeryType":"CABG",
                 "surgeryDate":"2026-11-01","dischargeDate":"2026-11-08","timezone":"Asia/Dhaka"}""";

        String json = asJson(clinician, post("/api/v1/patients"), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.initialPin").value(matchesPattern("\\d{6}")))
                .andExpect(jsonPath("$.patient.displayName").value("Karim Ali"))
                .andExpect(jsonPath("$.patient.preferredLanguage").value("BN"))
                .andExpect(jsonPath("$.patient.riskLevel").value("STABLE"))
                .andExpect(jsonPath("$.patient.assignedClinicianId").value(clinician.current().clinicianId().toString()))
                .andReturn().getResponse().getContentAsString();

        String pin = JsonPath.read(json, "$.initialPin");
        mvc.perform(post("/api/v1/auth/patient/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"+8801799999001\",\"pin\":\"" + pin + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("PATIENT"));
    }

    @Test
    void registeringAnExistingPhoneIsAConflict() throws Exception {
        asJson(clinician, post("/api/v1/patients"), "{\"displayName\":\"Dup\",\"phone\":\"" + patient.phone() + "\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void registrationIsValidated() throws Exception {
        asJson(clinician, post("/api/v1/patients"), "{\"displayName\":\"\",\"phone\":\"01700\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)));
        asJson(clinician, post("/api/v1/patients"), "{\"displayName\":\"X\",\"phone\":\"+8801799999002\",\"timezone\":\"Mars/Base\"}")
                .andExpect(status().isBadRequest());
        asJson(clinician, post("/api/v1/patients"), """
                {"displayName":"X","phone":"+8801799999003","surgeryDate":"2026-11-08","dischargeDate":"2026-11-01"}""")
                .andExpect(status().isBadRequest());
    }

    // ---- detail / update ----

    @Test
    void detailIncludesSevenDayStats() throws Exception {
        UUID pid = patient.current().patientId();
        checkIns.save(CheckIn.builder(UUID.randomUUID(), pid, Instant.now().minus(Duration.ofDays(1))).build());
        checkIns.save(CheckIn.builder(UUID.randomUUID(), pid, Instant.now().minus(Duration.ofDays(9))).build());
        Medication m = medications.save(new Medication(pid, "Aspirin", "75 mg", null));
        MedicationSchedule s = schedules.save(new MedicationSchedule(m.getId(), LocalTime.of(8, 0), EnumSet.allOf(DayOfWeek.class)));
        em.flush();
        jdbc.update("update medication_schedule set created_at = now() - interval '30 days' where id = ?", s.getId());
        em.clear();
        // take yesterday's dose (Dhaka time), leave the others unlogged
        Instant yesterday8 = Instant.now().atZone(ZoneId.of("Asia/Dhaka")).toLocalDate().minusDays(1)
                .atTime(8, 0).atZone(ZoneId.of("Asia/Dhaka")).toInstant();
        logs.save(new MedicationLog(UUID.randomUUID(), pid, s.getId(), yesterday8, true, yesterday8));

        as(clinician, get("/api/v1/patients/" + pid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Patient"))
                .andExpect(jsonPath("$.assignedClinicianName").value("Dr. Test"))
                .andExpect(jsonPath("$.stats.checkInsLast7Days").value(1))
                .andExpect(jsonPath("$.stats.dosesTaken").value(1))
                .andExpect(jsonPath("$.stats.dosesDue").value(org.hamcrest.Matchers.greaterThanOrEqualTo(6)))
                .andExpect(jsonPath("$.stats.openAlerts.HIGH").value(0))
                .andExpect(jsonPath("$.stats.exerciseSessionsPlanned").value(0));
    }

    @Test
    void anotherCliniciansPatientIsForbiddenAndAnUnknownOneIsNotFound() throws Exception {
        String url = "/api/v1/patients/" + patient.current().patientId();
        as(otherClinician, get(url)).andExpect(status().isForbidden());
        as(otherClinician, get(url + "/check-ins")).andExpect(status().isForbidden());
        as(otherClinician, get(url + "/trends")).andExpect(status().isForbidden());
        asJson(otherClinician, put(url), "{\"displayName\":\"X\",\"phone\":\"+8801799999004\"}").andExpect(status().isForbidden());
        as(clinician, get("/api/v1/patients/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void updateReplacesTheProfile() throws Exception {
        String url = "/api/v1/patients/" + patient.current().patientId();
        asJson(clinician, put(url), """
                {"displayName":"Rahim U.","phone":"+8801799999005","preferredLanguage":"JA","sex":"MALE",
                 "surgeryType":"PCI","timezone":"Asia/Tokyo"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Rahim U."))
                .andExpect(jsonPath("$.phone").value("+8801799999005"))
                .andExpect(jsonPath("$.preferredLanguage").value("JA"))
                .andExpect(jsonPath("$.timezone").value("Asia/Tokyo"));
    }

    @Test
    void updatingToAnotherAccountsPhoneIsAConflict() throws Exception {
        Account other = accounts.patient(clinic, clinician);
        asJson(clinician, put("/api/v1/patients/" + patient.current().patientId()),
                "{\"displayName\":\"X\",\"phone\":\"" + other.phone() + "\"}")
                .andExpect(status().isConflict());
    }

    // ---- check-ins / trends ----

    @Test
    void checkInHistoryCanBeLimitedToADateRange() throws Exception {
        UUID pid = patient.current().patientId();
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        UUID inRange = UUID.randomUUID();
        checkIns.save(CheckIn.builder(inRange, pid, now.minus(Duration.ofDays(2))).build());
        checkIns.save(CheckIn.builder(UUID.randomUUID(), pid, now.minus(Duration.ofDays(10))).build());

        as(clinician, get("/api/v1/patients/" + pid + "/check-ins")
                .param("from", now.minus(Duration.ofDays(5)).toString()).param("to", now.toString()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(inRange.toString()));
        as(clinician, get("/api/v1/patients/" + pid + "/check-ins")
                .param("from", now.toString()).param("to", now.minus(Duration.ofDays(5)).toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void trendsReturnOnePointPerCheckInOldestFirst() throws Exception {
        UUID pid = patient.current().patientId();
        checkIns.save(CheckIn.builder(UUID.randomUUID(), pid, Instant.now().minus(Duration.ofDays(2)))
                .pain(3).systolic(130).diastolic(85).build());
        checkIns.save(CheckIn.builder(UUID.randomUUID(), pid, Instant.now().minus(Duration.ofDays(1)))
                .pain(5).build()); // no BP entered
        checkIns.save(CheckIn.builder(UUID.randomUUID(), pid, Instant.now().minus(Duration.ofDays(40))).pain(9).build());

        as(clinician, get("/api/v1/patients/" + pid + "/trends").param("metric", "BLOOD_PRESSURE").param("days", "30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points", hasSize(1)))
                .andExpect(jsonPath("$.points[0].values.systolic").value(130))
                .andExpect(jsonPath("$.points[0].values.diastolic").value(85));
        as(clinician, get("/api/v1/patients/" + pid + "/trends"))
                .andExpect(jsonPath("$.points", hasSize(2)))
                .andExpect(jsonPath("$.points[0].values.pain").value(3))
                .andExpect(jsonPath("$.points[1].values.pain").value(5))
                .andExpect(jsonPath("$.points[1].values.breathlessness").value(0));
    }

    @Test
    void trendParametersAreValidated() throws Exception {
        String url = "/api/v1/patients/" + patient.current().patientId() + "/trends";
        as(clinician, get(url).param("days", "0")).andExpect(status().isBadRequest());
        as(clinician, get(url).param("days", "366")).andExpect(status().isBadRequest());
        as(clinician, get(url).param("metric", "MOOD")).andExpect(status().isBadRequest());
    }

    @Test
    void registeredPatientCountsAsMine() throws Exception {
        String json = asJson(clinician, post("/api/v1/patients"), "{\"displayName\":\"New\",\"phone\":\"+8801799999006\"}")
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(json, "$.patient.id");

        as(clinician, get("/api/v1/patients/" + id)).andExpect(status().isOk());
        assertThat(patients.findById(UUID.fromString(id)).orElseThrow().getClinicId()).isEqualTo(clinic.getId());
    }
}
