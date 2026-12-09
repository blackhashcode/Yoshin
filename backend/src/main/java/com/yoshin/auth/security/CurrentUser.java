package com.yoshin.auth.security;

import com.yoshin.auth.domain.Role;
import java.util.UUID;

/**
 * The authenticated caller, built from the access token. Controllers receive it with
 * {@code @AuthenticationPrincipal CurrentUser user}.
 *
 * @param patientId   set for PATIENT users (their own patient record)
 * @param clinicianId set for CLINICIAN users
 */
public record CurrentUser(UUID userId, Role role, UUID patientId, UUID clinicianId) {

    public boolean is(Role r) {
        return role == r;
    }
}
