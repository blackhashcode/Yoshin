package com.yoshin.sync.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.domain.AlertType;
import com.yoshin.checkin.api.CheckInDtos.CreateCheckInRequest;
import com.yoshin.checkin.domain.CheckInSource;
import com.yoshin.checkin.domain.SymptomLevel;
import com.yoshin.exercise.api.ExerciseSessionDtos.CreateExerciseSessionRequest;
import com.yoshin.patient.api.MedicationLogDtos.CreateMedicationLogRequest;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.domain.Sex;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class SyncDtos {

    private SyncDtos() {}

    public static final int MAX_ITEMS_PER_LIST = 500;

    // ---- push ----

    @Schema(description = "Records created offline. Each item carries its device-generated `id`; sending an item "
            + "again is safe. Lists may be empty or omitted; at most 500 items per list.")
    public record PushRequest(
            @Size(max = MAX_ITEMS_PER_LIST) List<CreateCheckInRequest> checkIns,
            @Size(max = MAX_ITEMS_PER_LIST) List<CreateMedicationLogRequest> medicationLogs,
            @Size(max = MAX_ITEMS_PER_LIST) List<CreateExerciseSessionRequest> exerciseSessions) {

        public List<CreateCheckInRequest> checkInsOrEmpty() { return checkIns == null ? List.of() : checkIns; }
        public List<CreateMedicationLogRequest> medicationLogsOrEmpty() { return medicationLogs == null ? List.of() : medicationLogs; }
        public List<CreateExerciseSessionRequest> exerciseSessionsOrEmpty() { return exerciseSessions == null ? List.of() : exerciseSessions; }
    }

    @Schema(description = "A record that was not stored. Resend it only if the reason says to retry; otherwise fix or drop it.")
    public record Rejected(
            @Schema(nullable = true, description = "null when the item had no id") UUID id,
            @Schema(example = "checkIn: pain must be less than or equal to 10") String reason) {}

    @Schema(description = "`accepted` lists every stored id, including ones stored by an earlier push: the device "
            + "can mark them synced. Alerts raised by pushed check-ins arrive with the next pull.")
    public record PushResponse(List<UUID> accepted, List<Rejected> rejected, Instant serverTime) {}

    // ---- pull ----

    @Schema(description = "Changes since `since`. Upsert each item by id; an item with `deletedAt` set must be removed. "
            + "Send `serverTime` as the next `since`.")
    public record PullResponse(Changes changes, Instant serverTime) {}

    @Schema(description = "One list per synced table. FAMILY users receive only `alerts`; the other lists are empty.")
    public record Changes(
            List<SyncPatient> patients,
            List<SyncMedication> medications,
            List<SyncMedicationSchedule> medicationSchedules,
            List<SyncMedicationLog> medicationLogs,
            List<SyncCheckIn> checkIns,
            List<SyncExercisePlan> exercisePlans,
            List<SyncExerciseSession> exerciseSessions,
            List<SyncAlert> alerts) {

        public static Changes alertsOnly(List<SyncAlert> alerts) {
            return new Changes(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), alerts);
        }
    }

    public record SyncPatient(UUID id, String displayName, LocalDate dateOfBirth, Sex sex, String surgeryType,
                              LocalDate surgeryDate, LocalDate dischargeDate, RiskLevel riskLevel,
                              String emergencyPhone, String timezone, String assignedClinicianName,
                              Instant updatedAt, Instant deletedAt) {}

    public record SyncMedication(UUID id, String name, String dose, String instructions, boolean active,
                                 Instant updatedAt, Instant deletedAt) {}

    public record SyncMedicationSchedule(UUID id, UUID medicationId,
                                         @JsonFormat(pattern = "HH:mm")
                                         @Schema(type = "string", example = "08:00", description = "Local time in the patient's timezone")
                                         LocalTime timeOfDay,
                                         Set<DayOfWeek> daysOfWeek, Instant updatedAt, Instant deletedAt) {}

    public record SyncMedicationLog(UUID id, UUID medicationScheduleId, Instant scheduledFor, boolean taken,
                                    Instant loggedAt, Instant updatedAt, Instant deletedAt) {}

    public record SyncCheckIn(UUID id, Instant checkedInAt, int pain, SymptomLevel breathlessness,
                              SymptomLevel fatigue, Integer heartRate, Integer systolic, Integer diastolic,
                              boolean chestPain, boolean emergencyFlag, String notes, CheckInSource source,
                              Instant updatedAt, Instant deletedAt) {}

    @Schema(description = "A planned exercise with the exercise's details embedded")
    public record SyncExercisePlan(UUID id, UUID exerciseId, int frequencyPerWeek, boolean active,
                                   Map<String, String> title, String videoUrl, int durationMinutes,
                                   @Schema(description = "Safety questions as configured (JSON array)") Object safetyQuestions,
                                   Instant updatedAt, Instant deletedAt) {}

    public record SyncExerciseSession(UUID id, UUID exerciseId, Instant startedAt, boolean completed,
                                      boolean safetyCheckPassed, Instant updatedAt, Instant deletedAt) {}

    public record SyncAlert(UUID id, UUID patientId, String patientName, AlertType type, AlertSeverity severity,
                            String messageKey, Map<String, Object> details, AlertStatus status, UUID sourceCheckInId,
                            Instant createdAt, Instant acknowledgedAt, Instant resolvedAt,
                            @Schema(nullable = true, description = "When this user read it; null = unread") Instant readAt,
                            Instant updatedAt, Instant deletedAt) {}
}
