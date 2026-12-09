package com.yoshin.exercise.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public final class ExerciseSessionDtos {

    private ExerciseSessionDtos() {}

    @Schema(description = "An exercise session. `id` is generated on the device.")
    public record CreateExerciseSessionRequest(
            @NotNull UUID id,
            @NotNull UUID exerciseId,
            @NotNull @Schema(example = "2026-12-09T10:00:00Z") Instant startedAt,
            @NotNull Boolean completed,
            @NotNull @Schema(description = "All safety questions answered safely before starting") Boolean safetyCheckPassed) {}

    public record ExerciseSessionResponse(UUID id, UUID exerciseId, Instant startedAt, boolean completed,
                                          boolean safetyCheckPassed) {}
}
