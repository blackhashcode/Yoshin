package com.yoshin.clinician.api;

import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.clinician.domain.TaskStatus;
import com.yoshin.patient.domain.RiskLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/** Clinical notes, follow-up tasks (FR-12) and the dashboard summary. */
public final class ClinicianWorkDtos {

    private ClinicianWorkDtos() {}

    public record CreateNoteRequest(
            @NotBlank @Size(max = 4000) @Schema(example = "Reviewed BP log. Continue current dose; recheck in 1 week.") String body) {}

    public record NoteResponse(UUID id, UUID patientId, UUID clinicianId,
                               @Schema(example = "Dr. Amina Rahman") String clinicianName, String body, Instant createdAt) {}

    public record CreateTaskRequest(
            @NotNull UUID patientId,
            @NotBlank @Size(max = 200) @Schema(example = "Call about missed doses") String title,
            @NotNull @Schema(example = "2026-12-12") LocalDate dueDate) {}

    @Schema(description = "Change any of the fields; omitted fields stay as they are. DONE sets completedAt; OPEN clears it.")
    public record UpdateTaskRequest(
            @Size(min = 1, max = 200) @Schema(nullable = true) String title,
            @Schema(nullable = true) LocalDate dueDate,
            @Schema(nullable = true, example = "DONE") TaskStatus status) {}

    public record TaskResponse(UUID id, UUID patientId, @Schema(example = "Rahim Uddin") String patientName, String title,
                               LocalDate dueDate, TaskStatus status, Instant completedAt,
                               @Schema(description = "OPEN and due before today") boolean overdue, Instant createdAt) {}

    @Schema(description = "Counts for the dashboard header. \"Today\" is each patient's own calendar day in their timezone.")
    public record DashboardSummary(
            @Schema(example = "12") long patients,
            @Schema(example = "{\"HIGH\":2,\"WATCH\":3,\"STABLE\":7}") Map<RiskLevel, Long> byRisk,
            @Schema(description = "Patients who checked in today", example = "8") long checkedInToday,
            @Schema(description = "checkedInToday / patients; null with no patients", example = "0.667", nullable = true)
            Double checkInRateToday,
            @Schema(description = "Patients with no check-in yet today", example = "4") long missedToday,
            @Schema(description = "OPEN alerts by severity", example = "{\"HIGH\":2,\"WATCH\":5}") Map<AlertSeverity, Long> openAlerts,
            @Schema(description = "My OPEN tasks", example = "6") long openTasks,
            @Schema(description = "My OPEN tasks due before today", example = "1") long overdueTasks) {}
}
