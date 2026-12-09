package com.yoshin.auth.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yoshin.clinician.domain.Clinic;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 200 / 401 / 403 for every role and ownership rule in backend/CLAUDE.md, through real HTTP requests
 * (URL rules in SecurityConfig + PatientAccessPolicy via the test-only probe endpoints).
 */
@ApiIntegrationTest
class AuthorizationRulesTest {

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;

    Account clinician;
    Account otherClinician;
    Account patient;
    Account otherPatient;
    Account family;
    Account familyNoAlerts;
    Account unlinkedFamily;
    Account admin;

    @BeforeEach
    void setUp() {
        Clinic clinic = accounts.clinic();
        clinician = accounts.clinician(clinic);
        otherClinician = accounts.clinician(clinic);
        patient = accounts.patient(clinic, clinician);
        otherPatient = accounts.patient(clinic, otherClinician);
        family = accounts.family(patient, true);
        familyNoAlerts = accounts.family(patient, false);
        unlinkedFamily = accounts.family(null, true);
        admin = accounts.admin();
    }

    private ResultActions getAs(Account who, String path) throws Exception {
        var request = get(path);
        if (who != null) {
            request.header(HttpHeaders.AUTHORIZATION, accounts.bearer(who));
        }
        return mvc.perform(request);
    }

    private String clinicalProbe(Account p) {
        return "/api/v1/patients/" + p.current().patientId() + "/access-probe";
    }

    private String alertProbe(Account p) {
        return "/api/v1/me/alerts/access-probe/" + p.current().patientId();
    }

    @Nested
    class ClinicianSeesOnlyAssignedPatients {

        @Test
        void assignedPatient200() throws Exception {
            getAs(clinician, clinicalProbe(patient))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.patientId").value(patient.current().patientId().toString()));
        }

        @Test
        void unassignedPatient403() throws Exception {
            getAs(clinician, clinicalProbe(otherPatient))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.type").value("https://yoshin.app/problems/forbidden"));
        }

        @Test
        void unknownPatient404() throws Exception {
            getAs(clinician, "/api/v1/patients/" + UUID.randomUUID() + "/access-probe")
                    .andExpect(status().isNotFound());
        }

        @Test
        void noToken401() throws Exception {
            getAs(null, clinicalProbe(patient)).andExpect(status().isUnauthorized());
        }

        @Test
        void otherRolesCannotUseClinicianEndpoints403() throws Exception {
            for (Account who : new Account[] {patient, family, admin}) {
                getAs(who, clinicalProbe(patient)).andExpect(status().isForbidden());
            }
        }
    }

    @Nested
    class PatientSeesOnlyThemselves {

        @Test
        void ownAlerts200() throws Exception {
            getAs(patient, alertProbe(patient)).andExpect(status().isOk());
        }

        @Test
        void otherPatientsAlerts403() throws Exception {
            getAs(patient, alertProbe(otherPatient)).andExpect(status().isForbidden());
        }

        @Test
        void noToken401() throws Exception {
            getAs(null, alertProbe(patient)).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class FamilySeesOnlyLinkedPatientsAlerts {

        @Test
        void linkedPatientsAlerts200() throws Exception {
            getAs(family, alertProbe(patient)).andExpect(status().isOk());
        }

        @Test
        void unlinkedPatientsAlerts403() throws Exception {
            getAs(family, alertProbe(otherPatient)).andExpect(status().isForbidden());
            getAs(unlinkedFamily, alertProbe(patient)).andExpect(status().isForbidden());
        }

        @Test
        void contactNotReceivingAlerts403() throws Exception {
            getAs(familyNoAlerts, alertProbe(patient)).andExpect(status().isForbidden());
        }

        @Test
        void familyCannotUsePatientOnlyEndpoints403() throws Exception {
            getAs(family, "/api/v1/me/check-ins").andExpect(status().isForbidden());
            getAs(family, "/api/v1/me/profile").andExpect(status().isForbidden());
            mvc.perform(post("/api/v1/sync/push").header(HttpHeaders.AUTHORIZATION, accounts.bearer(family)))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    class StaffAreas {

        @Test
        void clinicianCannotReadPatientAppAlerts403() throws Exception {
            getAs(clinician, alertProbe(patient)).andExpect(status().isForbidden());
        }

        @Test
        void onlyAdminsReachAdminEndpoints() throws Exception {
            for (Account who : new Account[] {clinician, patient, family}) {
                getAs(who, "/api/v1/admin/clinicians").andExpect(status().isForbidden());
            }
            // allowed past security; the endpoint itself arrives in a later prompt
            getAs(admin, "/api/v1/admin/clinicians").andExpect(status().isNotFound());
            getAs(null, "/api/v1/admin/clinicians").andExpect(status().isUnauthorized());
        }

        @Test
        void patientAppEndpointsAreClosedToStaff403() throws Exception {
            getAs(clinician, "/api/v1/me/check-ins").andExpect(status().isForbidden());
            getAs(admin, "/api/v1/sync/pull").andExpect(status().isForbidden());
        }
    }
}
