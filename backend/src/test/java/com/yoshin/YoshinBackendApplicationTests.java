package com.yoshin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yoshin.support.ApiIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Full application against a real PostgreSQL (Testcontainers). Skipped when Docker is not running. */
@ApiIntegrationTest
class YoshinBackendApplicationTests {

    @Autowired
    MockMvc mvc;

    @Test
    void healthIsUpAndPublic() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void openApiSpecIsPublicAndDocumentsAuth() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Yoshin API"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/patient/login'].post.summary").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me'].get.summary").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    /** Generated client types (web gen:api) need a schema on every success response, examples or not. */
    @Test
    void everySuccessResponseHasASchema() throws Exception {
        String spec = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        JsonNode paths = new ObjectMapper().readTree(spec).path("paths");
        List<String> missing = new ArrayList<>();
        paths.properties().forEach(path -> path.getValue().properties().forEach(op ->
                op.getValue().path("responses").properties().forEach(response -> {
                    if (response.getKey().startsWith("2")) {
                        response.getValue().path("content").properties().forEach(media -> {
                            if (!media.getValue().has("schema")) {
                                missing.add(op.getKey().toUpperCase() + " " + path.getKey() + " " + response.getKey());
                            }
                        });
                    }
                })));
        assertThat(missing).isEmpty();
        assertThat(new ObjectMapper().readTree(spec).at("/components/schemas/PageResponsePatientSummary").isMissingNode())
                .isFalse();
    }

    @Test
    void swaggerUiIsPublic() throws Exception {
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
    }

    @Test
    void protectedEndpointReturnsProblemDetail401() throws Exception {
        mvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value("/api/v1/me"));
    }
}
