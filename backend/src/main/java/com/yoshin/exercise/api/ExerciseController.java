package com.yoshin.exercise.api;

import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.exercise.api.ExercisePlanDtos.ExerciseResponse;
import com.yoshin.exercise.api.ExercisePlanDtos.PlanItemRequest;
import com.yoshin.exercise.api.ExercisePlanDtos.PlanItemResponse;
import com.yoshin.exercise.api.ExercisePlanDtos.ReplacePlanRequest;
import com.yoshin.exercise.service.ExercisePlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Clinician: care plan")
@ApiResponse(responseCode = "401", description = "Missing or invalid token",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Not a CLINICIAN, or not this clinician's patient",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
public class ExerciseController {

    private static final String PLAN_ITEM_EXAMPLE = """
            {"id":"7a2e...","frequencyPerWeek":5,"active":true,"updatedAt":"2026-12-09T05:00:00Z",
             "exercise":{"id":"c3f1...","title":{"en":"Walking","bn":"হাঁটা","ja":"ウォーキング"},
             "videoUrl":"https://example.org/walking.mp4","durationMinutes":10,
             "safetyQuestions":[{"key":"chestPainNow","en":"Do you have chest pain right now?"}]}}""";

    private static final String PAGE_START = "{\"content\":[";
    private static final String PAGE_END = "],\"page\":0,\"size\":20,\"totalElements\":1,\"totalPages\":1}";
    private static final String EXERCISE_EXAMPLE = """
            {"id":"c3f1...","title":{"en":"Walking","bn":"হাঁটা","ja":"ウォーキング"},"videoUrl":"https://example.org/walking.mp4",
             "durationMinutes":10,"safetyQuestions":[{"key":"chestPainNow","en":"Do you have chest pain right now?"}]}""";

    private final ExercisePlanService service;

    public ExerciseController(ExercisePlanService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/exercises")
    @Operation(summary = "Exercise catalogue (CLINICIAN)", description = "Exercises that can be added to a plan.")
    @ApiResponse(responseCode = "200", description = "A page of exercises",
            content = @Content(examples = @ExampleObject(value = PAGE_START + EXERCISE_EXAMPLE + PAGE_END)))
    public PageResponse<ExerciseResponse> catalogue(@ParameterObject @PageableDefault(size = 50, sort = "titleEn") Pageable pageable) {
        return service.catalogue(pageable);
    }

    @GetMapping("/api/v1/patients/{patientId}/exercise-plan")
    @Operation(summary = "A patient's exercise plan")
    @ApiResponse(responseCode = "200", description = "A page of plan items",
            content = @Content(examples = @ExampleObject(value = PAGE_START + PLAN_ITEM_EXAMPLE + PAGE_END)))
    public PageResponse<PlanItemResponse> plan(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                               @PathVariable UUID patientId,
                                               @ParameterObject @PageableDefault(size = 50) Pageable pageable) {
        return service.plan(user, patientId, pageable);
    }

    @PostMapping("/api/v1/patients/{patientId}/exercise-plan")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an exercise to the plan",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {"exerciseId":"c3f1a2b4-0000-4000-8000-000000000001","frequencyPerWeek":5}"""))))
    @ApiResponse(responseCode = "201", description = "Added", content = @Content(examples = @ExampleObject(value = PLAN_ITEM_EXAMPLE)))
    @ApiResponse(responseCode = "404", description = "No such patient or exercise",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "The exercise is already in the plan",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public PlanItemResponse add(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                @PathVariable UUID patientId, @Valid @RequestBody PlanItemRequest request) {
        return service.add(user, patientId, request);
    }

    @PutMapping("/api/v1/patients/{patientId}/exercise-plan")
    @Operation(summary = "Replace the whole exercise plan", description = "Exercises not listed are removed from the plan.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {"items":[{"exerciseId":"c3f1a2b4-0000-4000-8000-000000000001","frequencyPerWeek":5},
                              {"exerciseId":"c3f1a2b4-0000-4000-8000-000000000002","frequencyPerWeek":3}]}"""))))
    @ApiResponse(responseCode = "200", description = "The new plan",
            content = @Content(examples = @ExampleObject(value = "[" + PLAN_ITEM_EXAMPLE + "]")))
    @ApiResponse(responseCode = "400", description = "Validation failed or an exercise is listed twice",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such patient or exercise",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public List<PlanItemResponse> replace(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                          @PathVariable UUID patientId, @Valid @RequestBody ReplacePlanRequest request) {
        return service.replace(user, patientId, request.items());
    }
}
