package com.yoshin.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.yoshin.auth.domain.Role;
import com.yoshin.auth.repository.RefreshTokenRepository;
import com.yoshin.auth.service.TokenService;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.support.ApiIntegrationTest;
import com.yoshin.support.TestAccounts;
import com.yoshin.support.TestAccounts.Account;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@ApiIntegrationTest
class AuthApiTest {

    @Autowired MockMvc mvc;
    @Autowired TestAccounts accounts;
    @Autowired TokenService tokens;
    @Autowired RefreshTokenRepository refreshTokens;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;

    Clinic clinic;
    Account clinician;
    Account patient;

    @BeforeEach
    void setUp() {
        clinic = accounts.clinic();
        clinician = accounts.clinician(clinic);
        patient = accounts.patient(clinic, clinician);
    }

    private ResultActions patientLogin(String phone, String pin) throws Exception {
        return mvc.perform(post("/api/v1/auth/patient/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"" + phone + "\",\"pin\":\"" + pin + "\"}"));
    }

    private ResultActions staffLogin(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/staff/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"));
    }

    private static String field(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    // --- patient login -------------------------------------------------------------------------

    @Test
    void patientLoginReturnsTokensAndProfile() throws Exception {
        ResultActions result = patientLogin(patient.phone(), TestAccounts.PIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.role").value("PATIENT"))
                .andExpect(jsonPath("$.user.patientId").value(patient.current().patientId().toString()));

        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + field(result, "$.accessToken")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(patient.user().getId().toString()));
    }

    @Test
    void familyMemberLogsInThroughPatientLogin() throws Exception {
        Account family = accounts.family(patient, true);

        patientLogin(family.phone(), TestAccounts.PIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("FAMILY"))
                .andExpect(jsonPath("$.user.linkedPatientIds[0]").value(patient.current().patientId().toString()));
    }

    @Test
    void wrongPinAndUnknownPhoneGiveTheSameGeneric401() throws Exception {
        patientLogin(patient.phone(), "9999")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid credentials"));
        patientLogin("+8801799999999", TestAccounts.PIN)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid credentials"));
    }

    @Test
    void inactiveAccountCannotLogIn() throws Exception {
        patient.user().setActive(false);

        patientLogin(patient.phone(), TestAccounts.PIN).andExpect(status().isUnauthorized());
    }

    @Test
    void malformedPhoneOrPinIs400() throws Exception {
        patientLogin("01700000001", "12")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(2));
    }

    @Test
    void phoneIsLockedAfterFiveFailures() throws Exception {
        for (int i = 0; i < 5; i++) {
            patientLogin(patient.phone(), "0000").andExpect(status().isUnauthorized());
        }

        // even the correct PIN is refused while locked
        patientLogin(patient.phone(), TestAccounts.PIN)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.type").value("https://yoshin.app/problems/too-many-requests"));
    }

    // --- staff login ---------------------------------------------------------------------------

    @Test
    void clinicianLoginIsCaseInsensitiveOnEmail() throws Exception {
        staffLogin(clinician.email().toUpperCase(), TestAccounts.PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("CLINICIAN"))
                .andExpect(jsonPath("$.user.clinicianId").value(clinician.current().clinicianId().toString()))
                .andExpect(jsonPath("$.user.phone").value(nullValue()));
    }

    @Test
    void adminCanUseStaffLogin() throws Exception {
        Account admin = accounts.admin();

        staffLogin(admin.email(), TestAccounts.PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }

    @Test
    void wrongPasswordIs401() throws Exception {
        staffLogin(clinician.email(), "wrong-password").andExpect(status().isUnauthorized());
    }

    @Test
    void loginEndpointsDoNotCrossRoles() throws Exception {
        // credentials are correct in both cases; only the role is wrong for the endpoint
        Account clinicianWithPhone = accounts.clinician(clinic);
        clinicianWithPhone.user().setPhone("+8801788888888");
        clinicianWithPhone.user().setPasswordHash(passwordEncoder.encode("5678"));
        patientLogin("+8801788888888", "5678").andExpect(status().isUnauthorized());

        patient.user().setEmail("patient@test.local");
        staffLogin("patient@test.local", TestAccounts.PIN).andExpect(status().isUnauthorized());
    }

    // --- refresh -------------------------------------------------------------------------------

    @Test
    void refreshRotatesTheRefreshToken() throws Exception {
        String first = field(patientLogin(patient.phone(), TestAccounts.PIN), "$.refreshToken");

        ResultActions refreshed = refresh(first)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("PATIENT"));
        String second = field(refreshed, "$.refreshToken");

        assertThat(second).isNotEqualTo(first);
        refresh(second).andExpect(status().isOk());
    }

    @Test
    void reusingAnOldRefreshTokenRevokesAllSessions() throws Exception {
        String first = field(patientLogin(patient.phone(), TestAccounts.PIN), "$.refreshToken");
        String second = field(refresh(first), "$.refreshToken");

        refresh(first).andExpect(status().isUnauthorized());   // replay of a used token
        refresh(second).andExpect(status().isUnauthorized());  // so the newer one is revoked too
    }

    @Test
    void unknownRefreshTokenIs401() throws Exception {
        refresh("not-a-real-token").andExpect(status().isUnauthorized());
    }

    @Test
    void expiredRefreshTokenIs401() throws Exception {
        String raw = field(patientLogin(patient.phone(), TestAccounts.PIN), "$.refreshToken");
        entityManager.flush();
        jdbc.update("update refresh_token set expires_at = now() - interval '1 minute' where token_hash = ?",
                TokenService.sha256(raw));
        entityManager.clear(); // drop the cached entity so the service reads the expired row

        refresh(raw).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshForDeactivatedUserIs401() throws Exception {
        String raw = field(patientLogin(patient.phone(), TestAccounts.PIN), "$.refreshToken");
        patient.user().setActive(false);

        refresh(raw).andExpect(status().isUnauthorized());
    }

    @Test
    void staleBearerTokenDoesNotBlockLogin() throws Exception {
        mvc.perform(post("/api/v1/auth/patient/login").contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer garbage")
                        .content("{\"phone\":\"" + patient.phone() + "\",\"pin\":\"" + TestAccounts.PIN + "\"}"))
                .andExpect(status().isOk());
    }

    // --- /me and access tokens -----------------------------------------------------------------

    @Test
    void meRequiresAToken() throws Exception {
        mvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("https://yoshin.app/problems/unauthorized"));
    }

    @Test
    void meRejectsMalformedExpiredAndForeignTokens() throws Exception {
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());

        String expired = tokens.accessToken(patient.current(), Instant.now().minus(1, ChronoUnit.HOURS));
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + signedWithOtherSecret()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meForEachRole() throws Exception {
        Account family = accounts.family(patient, true);
        Account admin = accounts.admin();

        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, accounts.bearer(patient)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PATIENT"))
                .andExpect(jsonPath("$.patientId").value(patient.current().patientId().toString()))
                .andExpect(jsonPath("$.linkedPatientIds").value(empty()));
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, accounts.bearer(family)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkedPatientIds[0]").value(patient.current().patientId().toString()));
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, accounts.bearer(clinician)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clinicianId").value(clinician.current().clinicianId().toString()));
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, accounts.bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(Role.ADMIN.name()));
    }

    @Test
    void meForDeactivatedUserIs401() throws Exception {
        String bearer = accounts.bearer(patient);
        patient.user().setActive(false);

        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isUnauthorized());
    }

    private String signedWithOtherSecret() {
        var key = new SecretKeySpec("another-secret-another-secret-another-1".getBytes(StandardCharsets.UTF_8),
                "HmacSHA256");
        var encoder = NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("yoshin").subject(UUID.randomUUID().toString())
                .issuedAt(now).expiresAt(now.plusSeconds(600))
                .claim("typ", "access").claim("role", "ADMIN").build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
