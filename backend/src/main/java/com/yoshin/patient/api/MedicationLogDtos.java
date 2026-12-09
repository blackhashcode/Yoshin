package com.yoshin.patient.api;

import com.yoshin.patient.domain.RiskLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public final class MedicationLogDtos {

    private MedicationLogDtos() {}

    @Schema(description = "One scheduled dose, taken or missed. `id` is generated on the device.")
    public record CreateMedicationLogRequest(
            @NotNull UUID id,
            @NotNull UUID medicationScheduleId,
            @NotNull @Schema(description = "The dose's scheduled time (UTC)", example = "2026-12-09T02:00:00Z")
            Instant scheduledFor,
            @NotNull Boolean taken,
            @NotNull @Schema(description = "When the patient answered (device time)", example = "2026-12-09T02:31:00Z")
            Instant loggedAt) {}

    public record MedicationLogResponse(UUID id, UUID medicationScheduleId, Instant scheduledFor, boolean taken,
                                        Instant loggedAt) {}

    @Schema(description = "The stored log and the patient's risk level afterwards")
    public record MedicationLogResult(MedicationLogResponse log, RiskLevel riskLevel) {}
}
