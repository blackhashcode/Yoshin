package com.yoshin.auth.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yoshin.clinician.domain.Clinic;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Every clinician dashboard endpoint: 401 without a token, 403 for PATIENT, FAMILY and ADMIN. The role check
 * happens before the body or path is looked at, so placeholder ids and bodies are enough.
 */
@ApiIntegrationTest
class ClinicianEndpointRolesTest {

    static final String P = "/api/v1/patients/" + UUID.randomUUID();

    static Stream<String[]> endpoints() {
        return Stream.of(
                new String[] {"GET", "/api/v1/patients"},
                new String[] {"POST", "/api/v1/patients"},
                new String[] {"GET", P},
                new String[] {"PUT", P},
                new String[] {"GET", P + "/check-ins"},
                new String[] {"GET", P + "/trends"},
                new String[] {"GET", P + "/medications"},
                new String[] {"POST", P + "/medications"},
                new String[] {"PUT", P + "/medications/" + UUID.randomUUID()},
                new String[] {"DELETE", P + "/medications/" + UUID.randomUUID()},
                new String[] {"GET", P + "/exercise-plan"},
                new String[] {"POST", P + "/exercise-plan"},
                new String[] {"PUT", P + "/exercise-plan"},
                new String[] {"GET", P + "/family-contacts"},
                new String[] {"POST", P + "/family-contacts"},
                new String[] {"GET", P + "/notes"},
                new String[] {"POST", P + "/notes"},
                new String[] {"GET", "/api/v1/exercises"},
                new String[] {"GET", "/api/v1/alerts"},
                new String[] {"PATCH", "/api/v1/alerts/" + UUID.randomUUID()},
                new String[] {"GET", "/api/v1/tasks"},
                new String[] {"POST", "/api/v1/tasks"},
                new String[] {"PATCH", "/api/v1/tasks/" + UUID.randomUUID()},
                new String[] {"GET", "/api/v1/dashboard/summary"});
    }

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;

    Account patient;
    Account family;
    Account admin;

    @BeforeEach
    void setUp() {
        Clinic clinic = accounts.clinic();
        patient = accounts.patient(clinic, accounts.clinician(clinic));
        family = accounts.family(patient, true);
        admin = accounts.admin();
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("endpoints")
    void requiresATokenAndTheClinicianRole(String method, String path) throws Exception {
        var anonymous = request(HttpMethod.valueOf(method), path).contentType(MediaType.APPLICATION_JSON).content("{}");
        mvc.perform(anonymous).andExpect(status().isUnauthorized());
        for (Account who : new Account[] {patient, family, admin}) {
            mvc.perform(request(HttpMethod.valueOf(method), path).header("Authorization", accounts.bearer(who))
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }
    }
}
