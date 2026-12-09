package com.yoshin.alert.api;

import com.yoshin.alert.api.ClinicianAlertDtos.ClinicianAlertResponse;
import com.yoshin.alert.api.ClinicianAlertDtos.UpdateAlertRequest;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.service.ClinicianAlertService;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.pagination.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/alerts")
@Tag(name = "Clinician: alerts", description = "Alerts of my patients; acknowledge and resolve")
@ApiResponse(responseCode = "401", description = "Missing or invalid token",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Not a CLINICIAN, or not this clinician's patient",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
public class ClinicianAlertController {

    private static final String ALERT_EXAMPLE = """
            {"alert":{"id":"a1b2...","patientId":"18408cbf-c79b-dd7b-bf24-4396d4af1a57","type":"VITAL_OUT_OF_RANGE",
             "severity":"WATCH","messageKey":"alert.vitalOutOfRange",
             "details":{"violations":[{"vital":"systolic","value":172,"direction":"ABOVE","limit":160}]},
             "status":"RESOLVED","sourceCheckInId":"6f1c...","createdAt":"2026-12-09T03:15:02Z",
             "acknowledgedAt":"2026-12-09T04:00:00Z","resolvedAt":"2026-12-09T04:00:00Z",
             "resolutionNote":"Called the patient; BP normal on recheck."},"patientName":"Rahim Uddin"}""";

    private static final String PAGE_START = "{\"content\":[";
    private static final String PAGE_END = "],\"page\":0,\"size\":20,\"totalElements\":1,\"totalPages\":1}";

    private final ClinicianAlertService service;

    public ClinicianAlertController(ClinicianAlertService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Alerts across my patients", description = "Newest first by default. All filters are optional.")
    @ApiResponse(responseCode = "200", description = "A page of alerts",
            content = @Content(examples = @ExampleObject(value = PAGE_START + ALERT_EXAMPLE + PAGE_END)))
    public PageResponse<ClinicianAlertResponse> list(
            @Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) AlertSeverity severity,
            @Parameter(description = "Only this patient's alerts") @RequestParam(required = false) UUID patientId,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.list(user, status, severity, patientId, pageable);
    }

    @PatchMapping("/{alertId}")
    @Operation(summary = "Acknowledge or resolve an alert",
            description = "The patient's risk level is recalculated: resolving or acknowledging the last OPEN alert "
                    + "lowers it. Acknowledged alerts no longer count towards risk.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {"status":"RESOLVED","note":"Called the patient; BP normal on recheck."}"""))))
    @ApiResponse(responseCode = "200", description = "Updated", content = @Content(examples = @ExampleObject(value = ALERT_EXAMPLE)))
    @ApiResponse(responseCode = "404", description = "No such alert",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Not allowed from the current status (e.g. resolving twice)",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ClinicianAlertResponse update(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                         @PathVariable UUID alertId, @Valid @RequestBody UpdateAlertRequest request) {
        return service.update(user, alertId, request);
    }
}
