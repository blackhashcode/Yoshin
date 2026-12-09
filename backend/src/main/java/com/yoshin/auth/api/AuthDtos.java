package com.yoshin.auth.api;

import com.yoshin.auth.domain.Language;
import com.yoshin.auth.domain.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** Request/response bodies for {@code /auth/*} and {@code /me}. */
public final class AuthDtos {

    private AuthDtos() {}

    @Schema(description = "Patient or family-member login")
    public record PatientLoginRequest(
            @Schema(example = "+8801700000001")
            @NotBlank @Pattern(regexp = "^\\+[1-9]\\d{7,14}$", message = "must be in E.164 format, e.g. +8801700000001")
            String phone,
            @Schema(example = "1234")
            @NotBlank @Pattern(regexp = "^\\d{4,6}$", message = "must be 4 to 6 digits")
            String pin) {

        @Override
        public String toString() {
            return "PatientLoginRequest[phone=" + phone + ", pin=***]";
        }
    }

    @Schema(description = "Clinician or admin login")
    public record StaffLoginRequest(
            @Schema(example = "dr.rahman@yoshin.local") @NotBlank @Email String email,
            @Schema(example = "yoshin-demo") @NotBlank @Size(max = 200) String password) {

        @Override
        public String toString() {
            return "StaffLoginRequest[email=" + email + ", password=***]";
        }
    }

    public record RefreshRequest(@NotBlank @Size(max = 200) String refreshToken) {

        @Override
        public String toString() {
            return "RefreshRequest[refreshToken=***]";
        }
    }

    @Schema(description = "Issued tokens. The refresh token is single-use: every refresh returns a new one.")
    public record TokenResponse(
            String accessToken,
            String refreshToken,
            @Schema(example = "Bearer") String tokenType,
            @Schema(description = "Access token lifetime in seconds", example = "900") long expiresIn,
            MeResponse user) {}

    @Schema(description = "The signed-in user")
    public record MeResponse(
            UUID id,
            Role role,
            String displayName,
            Language preferredLanguage,
            @Schema(description = "PATIENT and FAMILY only") String phone,
            @Schema(description = "CLINICIAN and ADMIN only") String email,
            @Schema(description = "PATIENT only: the user's own patient record") UUID patientId,
            @Schema(description = "CLINICIAN only") UUID clinicianId,
            @Schema(description = "FAMILY only: patients whose alerts this user receives") List<UUID> linkedPatientIds) {}
}
