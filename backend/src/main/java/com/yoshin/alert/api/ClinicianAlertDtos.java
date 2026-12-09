package com.yoshin.alert.api;

import com.yoshin.alert.api.AlertDtos.AlertResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ClinicianAlertDtos {

    private ClinicianAlertDtos() {}

    /** Target status for PATCH /alerts/{id}. */
    public enum AlertAction { ACKNOWLEDGED, RESOLVED }

    @Schema(description = "Acknowledge (OPEN → ACKNOWLEDGED) or resolve (OPEN/ACKNOWLEDGED → RESOLVED) an alert")
    public record UpdateAlertRequest(
            @NotNull @Schema(example = "RESOLVED") AlertAction status,
            @Size(max = 1000) @Schema(example = "Called the patient; BP normal on recheck.", nullable = true) String note) {}

    @Schema(description = "An alert with the patient's name, for the dashboard")
    public record ClinicianAlertResponse(AlertResponse alert, @Schema(example = "Rahim Uddin") String patientName) {}
}
