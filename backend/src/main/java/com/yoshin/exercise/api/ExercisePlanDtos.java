package com.yoshin.exercise.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ExercisePlanDtos {

    private ExercisePlanDtos() {}

    @Schema(description = "An exercise from the catalogue")
    public record ExerciseResponse(
            UUID id,
            @Schema(example = "{\"en\":\"Walking\",\"bn\":\"হাঁটা\",\"ja\":\"ウォーキング\"}") Map<String, String> title,
            @Schema(nullable = true) String videoUrl,
            @Schema(example = "10") int durationMinutes,
            @Schema(description = "Safety questions as configured (JSON array)") Object safetyQuestions) {}

    @Schema(description = "One exercise in the patient's plan")
    public record PlanItemRequest(
            @NotNull UUID exerciseId,
            @NotNull @Min(1) @Max(21) @Schema(example = "5") Integer frequencyPerWeek) {}

    @Schema(description = "The whole plan. Exercises not listed are removed from the plan.")
    public record ReplacePlanRequest(@NotNull @Size(max = 30) List<@Valid @NotNull PlanItemRequest> items) {}

    public record PlanItemResponse(UUID id, int frequencyPerWeek, boolean active, ExerciseResponse exercise,
                                   Instant updatedAt) {}
}
