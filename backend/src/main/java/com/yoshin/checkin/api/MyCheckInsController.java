package com.yoshin.checkin.api;

import com.yoshin.auth.security.CurrentUser;
import com.yoshin.checkin.api.CheckInDtos.CheckInResponse;
import com.yoshin.checkin.api.CheckInDtos.CheckInResult;
import com.yoshin.checkin.api.CheckInDtos.CreateCheckInRequest;
import com.yoshin.checkin.service.CheckInService;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.common.web.UpsertResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/check-ins")
@Tag(name = "Patient app")
public class MyCheckInsController {

    private final CheckInService service;

    public MyCheckInsController(CheckInService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Submit a daily check-in (PATIENT)",
            description = "Runs the alert rules and returns any alerts raised plus the new risk level. "
                    + "Idempotent on `id`: resending the same check-in returns it with 200 and raises nothing new.")
    @ApiResponse(responseCode = "201", description = "Check-in stored")
    @ApiResponse(responseCode = "200", description = "Already stored earlier (same id)")
    @ApiResponse(responseCode = "400", description = "Validation failed or `checkedInAt` is in the future",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "The id is already used by another record",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<CheckInResult> submit(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                                @Valid @RequestBody CreateCheckInRequest request) {
        return UpsertResponses.of(service.submit(user.patientId(), request));
    }

    @GetMapping
    @Operation(summary = "My check-in history (PATIENT)", description = "Newest first by default.")
    @ApiResponse(responseCode = "200", description = "A page of check-ins")
    public PageResponse<CheckInResponse> history(
            @Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @ParameterObject @PageableDefault(sort = "checkedInAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.history(user.patientId(), pageable);
    }
}
