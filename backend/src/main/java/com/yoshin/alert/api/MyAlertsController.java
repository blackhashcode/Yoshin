package com.yoshin.alert.api;

import com.yoshin.alert.api.AlertDtos.InboxAlertResponse;
import com.yoshin.alert.service.PatientAlertService;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.pagination.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/alerts")
@Tag(name = "Patient app", description = "Endpoints used by the Android app (PATIENT, and FAMILY where noted)")
public class MyAlertsController {

    private final PatientAlertService service;

    public MyAlertsController(PatientAlertService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "My alerts (PATIENT, FAMILY)",
            description = "Alerts addressed to the signed-in user: their own (PATIENT) or their linked patients' "
                    + "(FAMILY). Newest first by default. Fetching marks them delivered.")
    @ApiResponse(responseCode = "200", description = "A page of alerts")
    @ApiResponse(responseCode = "403", description = "Not a PATIENT or FAMILY user",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public PageResponse<InboxAlertResponse> list(
            @Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.inbox(user, pageable);
    }

    @PatchMapping("/{alertId}/read")
    @Operation(summary = "Mark an alert as read (PATIENT, FAMILY)")
    @ApiResponse(responseCode = "204", description = "Marked as read (idempotent)")
    @ApiResponse(responseCode = "404", description = "No such alert in this user's inbox",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> markRead(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                         @PathVariable UUID alertId) {
        service.markRead(user, alertId);
        return ResponseEntity.noContent().build();
    }
}
