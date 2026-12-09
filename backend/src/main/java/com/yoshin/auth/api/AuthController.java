package com.yoshin.auth.api;

import com.yoshin.auth.api.AuthDtos.PatientLoginRequest;
import com.yoshin.auth.api.AuthDtos.RefreshRequest;
import com.yoshin.auth.api.AuthDtos.StaffLoginRequest;
import com.yoshin.auth.api.AuthDtos.TokenResponse;
import com.yoshin.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Login and token refresh (public)")
@SecurityRequirements // public: no bearer token
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/patient/login")
    @Operation(summary = "Patient or family login with phone + PIN",
            description = "Locked for 15 minutes after 5 failed attempts for the same phone.")
    @ApiResponse(responseCode = "200", description = "Logged in")
    @ApiResponse(responseCode = "400", description = "Malformed phone or PIN",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Invalid credentials",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429", description = "Too many failed attempts; see Retry-After",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public TokenResponse patientLogin(@Valid @RequestBody PatientLoginRequest request) {
        return auth.patientLogin(request.phone(), request.pin());
    }

    @PostMapping("/staff/login")
    @Operation(summary = "Clinician or admin login with email + password",
            description = "Locked for 15 minutes after 5 failed attempts for the same email.")
    @ApiResponse(responseCode = "200", description = "Logged in")
    @ApiResponse(responseCode = "401", description = "Invalid credentials",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429", description = "Too many failed attempts; see Retry-After",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public TokenResponse staffLogin(@Valid @RequestBody StaffLoginRequest request) {
        return auth.staffLogin(request.email(), request.password());
    }

    @PostMapping("/refresh")
    @Operation(summary = "Exchange a refresh token for new tokens",
            description = "Refresh tokens are single-use. Reusing an old one revokes all of the user's sessions.")
    @ApiResponse(responseCode = "200", description = "New access and refresh tokens")
    @ApiResponse(responseCode = "401", description = "Unknown, expired, revoked or reused refresh token",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return auth.refresh(request.refreshToken());
    }
}
