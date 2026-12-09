package com.yoshin.patient.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.exercise.domain.Exercise;
import com.yoshin.exercise.repository.ExerciseRepository;
import com.yoshin.patient.repository.FamilyContactRepository;
import com.yoshin.patient.repository.MedicationRepository;
import com.yoshin.patient.repository.MedicationScheduleRepository;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Medications, exercise plan and family contacts (FR-13). */
@ApiIntegrationTest
class CarePlanApiTest {

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;
    @Autowired MedicationRepository medications;
    @Autowired MedicationScheduleRepository schedules;
    @Autowired ExerciseRepository exercises;
    @Autowired FamilyContactRepository contacts;

    Clinic clinic;
    Account clinician;
    Account otherClinician;
    Account patient;
    String base;

    @BeforeEach
    void setUp() {
        clinic = accounts.clinicWithAlertDefaults();
        clinician = accounts.clinician(clinic);
        otherClinician = accounts.clinician(clinic);
        patient = accounts.patient(clinic, clinician);
        base = "/api/v1/patients/" + patient.current().patientId();
    }

    ResultActions as(Account who, MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", accounts.bearer(who)));
    }

    ResultActions asJson(Account who, MockHttpServletRequestBuilder req, String body) throws Exception {
        return as(who, req.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    static final String ASPIRIN = """
            {"name":"Aspirin","dose":"75 mg","instructions":"After breakfast",
             "schedules":[{"timeOfDay":"08:00","daysOfWeek":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"]},
                          {"timeOfDay":"20:00","daysOfWeek":["MONDAY"]}]}""";

    String addAspirin() throws Exception {
        return asJson(clinician, post(base + "/medications"), ASPIRIN)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    }

    // ---- medications ----

    @Test
    void addAndListMedicationsWithSchedules() throws Exception {
        String json = addAspirin();
        assertThat((String) JsonPath.read(json, "$.schedules[0].timeOfDay")).isEqualTo("08:00");
        assertThat((Boolean) JsonPath.read(json, "$.active")).isTrue();

        as(clinician, get(base + "/medications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Aspirin"))
                .andExpect(jsonPath("$.content[0].schedules", hasSize(2)))
                .andExpect(jsonPath("$.content[0].schedules[1].daysOfWeek[0]").value("MONDAY"));
    }

    @Test
    void updateKeepsListedSchedulesAddsNewOnesAndRemovesTheRest() throws Exception {
        String json = addAspirin();
        String medId = JsonPath.read(json, "$.id");
        String morning = JsonPath.read(json, "$.schedules[0].id");
        String evening = JsonPath.read(json, "$.schedules[1].id");

        asJson(clinician, put(base + "/medications/" + medId), """
                {"name":"Aspirin","dose":"150 mg","active":true,
                 "schedules":[{"id":"%s","timeOfDay":"09:00","daysOfWeek":["SUNDAY"]},
                              {"timeOfDay":"13:00","daysOfWeek":["SUNDAY"]}]}""".formatted(morning))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dose").value("150 mg"))
                .andExpect(jsonPath("$.schedules", hasSize(2)))
                .andExpect(jsonPath("$.schedules[0].id").value(morning))
                .andExpect(jsonPath("$.schedules[0].timeOfDay").value("09:00"));

        assertThat(schedules.findById(UUID.fromString(evening)).orElseThrow().getDeletedAt()).isNotNull();
    }

    @Test
    void scheduleIdsFromAnotherMedicationAreRejected() throws Exception {
        String first = JsonPath.read(addAspirin(), "$.schedules[0].id");
        String second = JsonPath.read(asJson(clinician, post(base + "/medications"),
                "{\"name\":\"Statin\",\"dose\":\"10 mg\",\"schedules\":[]}").andReturn().getResponse().getContentAsString(), "$.id");

        asJson(clinician, put(base + "/medications/" + second), """
                {"name":"Statin","dose":"10 mg","schedules":[{"id":"%s","timeOfDay":"21:00","daysOfWeek":["MONDAY"]}]}"""
                .formatted(first))
                .andExpect(status().isBadRequest());
    }

    @Test
    void medicationsAreValidated() throws Exception {
        asJson(clinician, post(base + "/medications"), """
                {"name":"A","dose":"1","schedules":[{"timeOfDay":"08:00","daysOfWeek":["MONDAY"]},
                                                    {"timeOfDay":"08:00","daysOfWeek":["TUESDAY"]}]}""")
                .andExpect(status().isBadRequest());
        asJson(clinician, post(base + "/medications"), """
                {"name":"A","dose":"1","schedules":[{"timeOfDay":"8am","daysOfWeek":["MONDAY"]}]}""")
                .andExpect(status().isBadRequest());
        asJson(clinician, post(base + "/medications"), """
                {"name":"","dose":"1","schedules":[{"timeOfDay":"08:00","daysOfWeek":[]}]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)));
    }

    @Test
    void deleteIsASoftDeleteOfTheMedicationAndItsSchedules() throws Exception {
        String json = addAspirin();
        String medId = JsonPath.read(json, "$.id");
        String scheduleId = JsonPath.read(json, "$.schedules[0].id");

        as(clinician, delete(base + "/medications/" + medId)).andExpect(status().isNoContent());

        assertThat(medications.findById(UUID.fromString(medId)).orElseThrow().getDeletedAt()).isNotNull();
        assertThat(schedules.findById(UUID.fromString(scheduleId)).orElseThrow().getDeletedAt()).isNotNull();
        as(clinician, get(base + "/medications")).andExpect(jsonPath("$.totalElements").value(0));
        as(clinician, delete(base + "/medications/" + medId)).andExpect(status().isNotFound());
    }

    @Test
    void anotherPatientsMedicationIsNotFound() throws Exception {
        String medId = JsonPath.read(addAspirin(), "$.id");
        Account other = accounts.patient(clinic, clinician);

        as(clinician, delete("/api/v1/patients/" + other.current().patientId() + "/medications/" + medId))
                .andExpect(status().isNotFound());
    }

    // ---- exercise plan ----

    @Test
    void exercisePlanCanBeBuiltFromTheCatalogue() throws Exception {
        Exercise walking = exercises.save(new Exercise("Walking", 10));
        Exercise stretch = exercises.save(new Exercise("Stretching", 5));

        as(clinician, get("/api/v1/exercises").param("size", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == '%s')].title.en".formatted(walking.getId())).value(org.hamcrest.Matchers.hasItem("Walking")));

        asJson(clinician, post(base + "/exercise-plan"), "{\"exerciseId\":\"%s\",\"frequencyPerWeek\":5}".formatted(walking.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.exercise.title.en").value("Walking"))
                .andExpect(jsonPath("$.frequencyPerWeek").value(5));
        asJson(clinician, post(base + "/exercise-plan"), "{\"exerciseId\":\"%s\",\"frequencyPerWeek\":3}".formatted(walking.getId()))
                .andExpect(status().isConflict());

        // replace: walking changes, stretching added
        asJson(clinician, put(base + "/exercise-plan"), """
                {"items":[{"exerciseId":"%s","frequencyPerWeek":3},{"exerciseId":"%s","frequencyPerWeek":7}]}"""
                .formatted(walking.getId(), stretch.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        // replace again without walking: it is removed
        asJson(clinician, put(base + "/exercise-plan"), "{\"items\":[{\"exerciseId\":\"%s\",\"frequencyPerWeek\":7}]}"
                .formatted(stretch.getId()))
                .andExpect(status().isOk());

        as(clinician, get(base + "/exercise-plan"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].exercise.title.en").value("Stretching"));
    }

    @Test
    void exercisePlanIsValidated() throws Exception {
        Exercise walking = exercises.save(new Exercise("Walking", 10));
        asJson(clinician, post(base + "/exercise-plan"), "{\"exerciseId\":\"%s\",\"frequencyPerWeek\":22}".formatted(walking.getId()))
                .andExpect(status().isBadRequest());
        asJson(clinician, post(base + "/exercise-plan"), "{\"exerciseId\":\"%s\",\"frequencyPerWeek\":2}".formatted(UUID.randomUUID()))
                .andExpect(status().isNotFound());
        asJson(clinician, put(base + "/exercise-plan"), """
                {"items":[{"exerciseId":"%1$s","frequencyPerWeek":3},{"exerciseId":"%1$s","frequencyPerWeek":4}]}"""
                .formatted(walking.getId()))
                .andExpect(status().isBadRequest());
    }

    // ---- family contacts ----

    @Test
    void contactWithoutLoginIsJustStored() throws Exception {
        asJson(clinician, post(base + "/family-contacts"), "{\"name\":\"Sumi\",\"phone\":\"+8801788888001\",\"relationship\":\"Daughter\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contact.hasLogin").value(false))
                .andExpect(jsonPath("$.contact.receivesAlerts").value(true))
                .andExpect(jsonPath("$.initialPin").doesNotExist());

        as(clinician, get(base + "/family-contacts"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Sumi"));
    }

    @Test
    void contactWithLoginGetsAFamilyAccountThatCanSeeAlerts() throws Exception {
        String json = asJson(clinician, post(base + "/family-contacts"),
                "{\"name\":\"Sumi\",\"phone\":\"+8801788888002\",\"createLogin\":true}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contact.hasLogin").value(true))
                .andExpect(jsonPath("$.initialPin").value(matchesPattern("\\d{6}")))
                .andReturn().getResponse().getContentAsString();
        String pin = JsonPath.read(json, "$.initialPin");

        String login = mvc.perform(post("/api/v1/auth/patient/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"+8801788888002\",\"pin\":\"" + pin + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("FAMILY"))
                .andExpect(jsonPath("$.user.linkedPatientIds[0]").value(patient.current().patientId().toString()))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(login, "$.accessToken");
        mvc.perform(get("/api/v1/me/alerts").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
    }

    @Test
    void anExistingFamilyAccountIsLinkedWithoutANewPin() throws Exception {
        Account relative = accounts.family(null, true);

        asJson(clinician, post(base + "/family-contacts"),
                "{\"name\":\"Relative\",\"phone\":\"%s\",\"createLogin\":true}".formatted(relative.phone()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contact.hasLogin").value(true))
                .andExpect(jsonPath("$.initialPin").doesNotExist());

        assertThat(contacts.findByUserId(relative.user().getId())).hasSize(1);
    }

    @Test
    void phonesOfNonFamilyAccountsAndDuplicateContactsAreConflicts() throws Exception {
        Account otherPatient = accounts.patient(clinic, clinician);
        asJson(clinician, post(base + "/family-contacts"),
                "{\"name\":\"X\",\"phone\":\"%s\",\"createLogin\":true}".formatted(otherPatient.phone()))
                .andExpect(status().isConflict());

        asJson(clinician, post(base + "/family-contacts"), "{\"name\":\"A\",\"phone\":\"+8801788888003\"}")
                .andExpect(status().isCreated());
        asJson(clinician, post(base + "/family-contacts"), "{\"name\":\"B\",\"phone\":\"+8801788888003\"}")
                .andExpect(status().isConflict());
    }

    // ---- authorization ----

    @Test
    void anotherCliniciansPatientIsForbiddenEverywhere() throws Exception {
        as(otherClinician, get(base + "/medications")).andExpect(status().isForbidden());
        asJson(otherClinician, post(base + "/medications"), ASPIRIN).andExpect(status().isForbidden());
        as(otherClinician, get(base + "/exercise-plan")).andExpect(status().isForbidden());
        asJson(otherClinician, put(base + "/exercise-plan"), "{\"items\":[]}").andExpect(status().isForbidden());
        as(otherClinician, get(base + "/family-contacts")).andExpect(status().isForbidden());
        asJson(otherClinician, post(base + "/family-contacts"), "{\"name\":\"A\",\"phone\":\"+8801788888004\"}")
                .andExpect(status().isForbidden());
    }
}
