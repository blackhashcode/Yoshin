package com.yoshin.patient.api;

import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.web.UpsertResponses;
import com.yoshin.patient.api.MedicationLogDtos.CreateMedicationLogRequest;
import com.yoshin.patient.api.MedicationLogDtos.MedicationLogResult;
import com.yoshin.patient.service.MedicationLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/medication-logs")
@Tag(name = "Patient app")
public class MyMedicationLogsController {

    private final MedicationLogService service;

    public MyMedicationLogsController(MedicationLogService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Log a dose as taken or missed (PATIENT)",
            description = "Idempotent on `id` and on the dose (schedule + scheduledFor): the first answer for a dose "
                    + "is kept. Missed doses may raise a missed-medication alert.")
    @ApiResponse(responseCode = "201", description = "Dose logged")
    @ApiResponse(responseCode = "200", description = "This dose was already logged")
    @ApiResponse(responseCode = "400", description = "Validation failed or `loggedAt` is in the future",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such medication schedule for this patient",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "The id is already used by another record",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<MedicationLogResult> log(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                                   @Valid @RequestBody CreateMedicationLogRequest request) {
        return UpsertResponses.of(service.log(user.patientId(), request));
    }
}
