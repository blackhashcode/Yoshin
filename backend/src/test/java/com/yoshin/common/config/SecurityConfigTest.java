package com.yoshin.common.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yoshin.auth.security.JwtConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Security rules without a database: public paths, 401 problem details, CORS. */
@WebMvcTest(controllers = SecurityConfigTest.ProbeController.class)
@Import({SecurityConfig.class, JwtConfig.class, SecurityConfigTest.ProbeController.class})
@TestPropertySource(properties = {
        "yoshin.cors.allowed-origins=http://localhost:5173",
        "yoshin.security.jwt.secret=test-secret-test-secret-test-secret-0123"})
class SecurityConfigTest {

    @RestController
    static class ProbeController {
        @GetMapping("/api/v1/auth/ping")
        String publicPing() {
            return "pong";
        }

        @GetMapping("/api/v1/private")
        String privatePing() {
            return "secret";
        }
    }

    @Autowired
    MockMvc mvc;

    @Test
    void authPathsArePublic() throws Exception {
        mvc.perform(get("/api/v1/auth/ping")).andExpect(status().isOk());
    }

    @Test
    void otherPathsRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/private"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://yoshin.app/problems/unauthorized"))
                .andExpect(jsonPath("$.instance").value("/api/v1/private"));
    }

    @Test
    @WithMockUser
    void authenticatedUserPasses() throws Exception {
        mvc.perform(get("/api/v1/private")).andExpect(status().isOk());
    }

    @Test
    void corsAllowsDashboardOrigin() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .options("/api/v1/private")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void corsRejectsUnknownOrigin() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .options("/api/v1/private")
                        .header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
