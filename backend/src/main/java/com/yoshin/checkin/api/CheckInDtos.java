package com.yoshin.checkin.api;

import com.yoshin.alert.api.AlertDtos.AlertResponse;
import com.yoshin.checkin.domain.CheckInSource;
import com.yoshin.checkin.domain.SymptomLevel;
import com.yoshin.patient.domain.RiskLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CheckInDtos {

    private CheckInDtos() {}

    @Schema(description = "A daily check-in. `id` is generated on the device; resending the same id is safe.")
    public record CreateCheckInRequest(
            @NotNull @Schema(example = "6f1c2a1e-6c1b-4d3e-9a51-2f0f8c7d1a01") UUID id,
            @NotNull @Schema(description = "When the patient answered (device time, UTC)", example = "2026-12-09T02:30:00Z")
            Instant checkedInAt,
            @NotNull @Min(0) @Max(10) @Schema(example = "3") Integer pain,
            @NotNull @Schema(example = "MILD") SymptomLevel breathlessness,
            @NotNull @Schema(example = "NONE") SymptomLevel fatigue,
            @Min(20) @Max(250) @Schema(example = "78", nullable = true) Integer heartRate,
            @Min(50) @Max(300) @Schema(example = "128", nullable = true) Integer systolic,
            @Min(20) @Max(200) @Schema(example = "82", nullable = true) Integer diastolic,
            @NotNull @Schema(example = "false") Boolean chestPain,
            @Size(max = 1000) @Schema(nullable = true) String notes) {}

    public record CheckInResponse(
            UUID id,
            UUID patientId,
            Instant checkedInAt,
            int pain,
            SymptomLevel breathlessness,
            SymptomLevel fatigue,
            Integer heartRate,
            Integer systolic,
            Integer diastolic,
            boolean chestPain,
            @Schema(description = "Set by the server: chest pain or severe breathlessness") boolean emergencyFlag,
            String notes,
            CheckInSource source,
            Instant createdAt) {}

    @Schema(description = "The stored check-in, the alerts it raised and the patient's risk level afterwards. "
            + "On a repeated request, `alertsRaised` lists the alerts that check-in raised the first time.")
    public record CheckInResult(CheckInResponse checkIn, List<AlertResponse> alertsRaised, RiskLevel riskLevel) {}
}
