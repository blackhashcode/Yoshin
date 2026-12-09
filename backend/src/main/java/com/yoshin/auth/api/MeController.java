package com.yoshin.auth.api;

import com.yoshin.auth.api.AuthDtos.MeResponse;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Auth")
public class MeController {

    private final AuthService auth;

    public MeController(AuthService auth) {
        this.auth = auth;
    }

    @GetMapping("/api/v1/me")
    @Operation(summary = "Current user, role and linked patient", description = "Any signed-in role.")
    @ApiResponse(responseCode = "200", description = "The signed-in user")
    @ApiResponse(responseCode = "401", description = "Missing, invalid or expired access token",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public MeResponse me(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user) {
        return auth.me(user);
    }
}
