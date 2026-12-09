package com.yoshin.patient.api;

import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.auth.domain.Language;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.domain.Sex;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PatientDtos {

    private PatientDtos() {}

    public static final String E164 = "^\\+[1-9]\\d{7,14}$";

    @Schema(description = "A row in the clinician's patient list")
    public record PatientSummary(
            UUID id,
            @Schema(example = "Rahim Uddin") String displayName,
            @Schema(example = "+8801700000001") String phone,
            RiskLevel riskLevel,
            @Schema(example = "CABG") String surgeryType,
            LocalDate surgeryDate,
            LocalDate dischargeDate,
            @Schema(nullable = true) Instant lastCheckInAt,
            @Schema(description = "OPEN alerts", example = "2") long openAlerts) {}

    @Schema(description = "Register a patient. The server creates their app login and returns a one-time PIN.")
    public record RegisterPatientRequest(
            @NotBlank @Size(max = 120) @Schema(example = "Rahim Uddin") String displayName,
            @NotBlank @Pattern(regexp = E164, message = "must be in E.164 format, e.g. +8801700000001")
            @Schema(example = "+8801700000099") String phone,
            @Schema(description = "Defaults to EN", nullable = true) Language preferredLanguage,
            @Past LocalDate dateOfBirth,
            Sex sex,
            @Size(max = 100) @Schema(example = "CABG") String surgeryType,
            @PastOrPresent LocalDate surgeryDate,
            @PastOrPresent LocalDate dischargeDate,
            @Pattern(regexp = E164, message = "must be in E.164 format") @Schema(example = "+8801710000099") String emergencyPhone,
            @Schema(description = "IANA zone id; defaults to Asia/Dhaka", example = "Asia/Dhaka", nullable = true) String timezone) {}

    @Schema(description = "Replace the patient's profile (all fields; omitted optional fields are cleared)")
    public record UpdatePatientRequest(
            @NotBlank @Size(max = 120) String displayName,
            @NotBlank @Pattern(regexp = E164, message = "must be in E.164 format") String phone,
            Language preferredLanguage,
            @Past LocalDate dateOfBirth,
            Sex sex,
            @Size(max = 100) String surgeryType,
            @PastOrPresent LocalDate surgeryDate,
            @PastOrPresent LocalDate dischargeDate,
            @Pattern(regexp = E164, message = "must be in E.164 format") String emergencyPhone,
            String timezone) {}

    @Schema(description = "Patient profile with summary statistics for the detail page")
    public record PatientDetail(
            UUID id,
            String displayName,
            String phone,
            Language preferredLanguage,
            LocalDate dateOfBirth,
            Sex sex,
            String surgeryType,
            LocalDate surgeryDate,
            LocalDate dischargeDate,
            String emergencyPhone,
            String timezone,
            RiskLevel riskLevel,
            UUID assignedClinicianId,
            String assignedClinicianName,
            Instant createdAt,
            PatientStats stats) {}

    @Schema(description = "Last 7 days unless stated otherwise")
    public record PatientStats(
            @Schema(nullable = true) Instant lastCheckInAt,
            @Schema(example = "6") long checkInsLast7Days,
            @Schema(description = "Doses due in the last 7 days (2 h grace)", example = "14") int dosesDue,
            @Schema(example = "12") int dosesTaken,
            @Schema(description = "dosesTaken / dosesDue, null when nothing was due", example = "0.86", nullable = true)
            Double medicationAdherence,
            @Schema(example = "3") long exerciseSessionsCompleted,
            @Schema(description = "Sum of active plan frequencies per week", example = "5") int exerciseSessionsPlanned,
            @Schema(description = "OPEN alerts by severity", example = "{\"HIGH\":0,\"WATCH\":2}")
            Map<AlertSeverity, Long> openAlerts) {}

    @Schema(description = "The registered patient and their first PIN. The PIN is shown only once: hand it to the patient.")
    public record RegisteredPatient(PatientDetail patient, @Schema(example = "482913") String initialPin) {}

    public enum TrendMetric { PAIN, BREATHLESSNESS, FATIGUE, HEART_RATE, BLOOD_PRESSURE }

    @Schema(description = "One check-in. Breathlessness and fatigue are 0 = NONE, 1 = MILD, 2 = SEVERE.")
    public record TrendPoint(
            Instant at,
            @Schema(example = "{\"systolic\":128,\"diastolic\":82}") Map<String, Integer> values) {}

    public record TrendResponse(
            @Schema(nullable = true, description = "null = all metrics") TrendMetric metric,
            int days,
            List<TrendPoint> points) {}
}
