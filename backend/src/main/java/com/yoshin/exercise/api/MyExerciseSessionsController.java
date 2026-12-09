package com.yoshin.exercise.api;

import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.web.UpsertResponses;
import com.yoshin.exercise.api.ExerciseSessionDtos.CreateExerciseSessionRequest;
import com.yoshin.exercise.api.ExerciseSessionDtos.ExerciseSessionResponse;
import com.yoshin.exercise.service.ExerciseSessionService;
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
@RequestMapping("/api/v1/me/exercise-sessions")
@Tag(name = "Patient app")
public class MyExerciseSessionsController {

    private final ExerciseSessionService service;

    public MyExerciseSessionsController(ExerciseSessionService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Log an exercise session (PATIENT)", description = "Idempotent on `id`.")
    @ApiResponse(responseCode = "201", description = "Session logged")
    @ApiResponse(responseCode = "200", description = "Already logged earlier (same id)")
    @ApiResponse(responseCode = "400", description = "Validation failed or `startedAt` is in the future",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such exercise",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "The id is already used by another record",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<ExerciseSessionResponse> log(
            @Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody CreateExerciseSessionRequest request) {
        return UpsertResponses.of(service.log(user.patientId(), request));
    }
}
