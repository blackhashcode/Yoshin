package com.yoshin.support;

import com.yoshin.auth.security.CurrentUser;
import com.yoshin.patient.service.PatientAccessPolicy;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only endpoints that run the real URL rules and {@link PatientAccessPolicy}, so ownership rules can be
 * tested end to end before the feature endpoints (Prompts 4 and 5) exist. Active only in API tests.
 */
@RestController
@Profile("test-probes")
class AccessProbeController {

    private final PatientAccessPolicy policy;

    AccessProbeController(PatientAccessPolicy policy) {
        this.policy = policy;
    }

    /** Lives under the CLINICIAN-only {@code /patients/**} area, like the real patient endpoints. */
    @GetMapping("/api/v1/patients/{patientId}/access-probe")
    Map<String, UUID> clinical(@AuthenticationPrincipal CurrentUser user, @PathVariable UUID patientId) {
        return Map.of("patientId", policy.requireClinicalAccess(user, patientId).getId());
    }

    /** Lives under the PATIENT/FAMILY {@code /me/alerts/**} area, like the real alert endpoints. */
    @GetMapping("/api/v1/me/alerts/access-probe/{patientId}")
    Map<String, UUID> alerts(@AuthenticationPrincipal CurrentUser user, @PathVariable UUID patientId) {
        return Map.of("patientId", policy.requireAlertAccess(user, patientId).getId());
    }
}
