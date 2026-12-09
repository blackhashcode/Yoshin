package com.yoshin.patient.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Medications with schedules, and family contacts, managed by the clinician (FR-13). */
public final class CarePlanDtos {

    private CarePlanDtos() {}

    @Schema(description = "A time the medication is taken")
    public record ScheduleRequest(
            @Schema(description = "Existing schedule id to keep it (and its dose history); omit for a new time",
                    nullable = true) UUID id,
            @NotNull @JsonFormat(pattern = "HH:mm")
            @Schema(type = "string", example = "08:00", description = "Local time in the patient's timezone (HH:mm)")
            LocalTime timeOfDay,
            @NotEmpty @Schema(example = "[\"MONDAY\",\"WEDNESDAY\",\"FRIDAY\"]") Set<DayOfWeek> daysOfWeek) {}

    @Schema(description = "A medication and all of its schedules. On update, schedules not listed are removed.")
    public record MedicationRequest(
            @NotBlank @Size(max = 120) @Schema(example = "Aspirin") String name,
            @NotBlank @Size(max = 60) @Schema(example = "75 mg") String dose,
            @Size(max = 500) @Schema(example = "After breakfast", nullable = true) String instructions,
            @Schema(description = "Defaults to true", nullable = true) Boolean active,
            @NotNull @Size(max = 12) List<@Valid @NotNull ScheduleRequest> schedules) {}

    public record ScheduleResponse(UUID id,
                                   @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "08:00") LocalTime timeOfDay,
                                   Set<DayOfWeek> daysOfWeek) {}

    public record MedicationResponse(UUID id, String name, String dose, String instructions, boolean active,
                                     List<ScheduleResponse> schedules, Instant updatedAt) {}

    @Schema(description = "A family contact. With `createLogin: true` the contact also gets a FAMILY login for the app "
            + "(or is linked to the existing FAMILY account with that phone).")
    public record FamilyContactRequest(
            @NotBlank @Size(max = 120) @Schema(example = "Sumi Uddin") String name,
            @NotBlank @Pattern(regexp = PatientDtos.E164, message = "must be in E.164 format")
            @Schema(example = "+8801710000001") String phone,
            @Size(max = 60) @Schema(example = "Daughter", nullable = true) String relationship,
            @Schema(description = "Receive this patient's alerts (defaults to true)", nullable = true) Boolean receivesAlerts,
            @Schema(description = "Create or link a FAMILY login (defaults to false)", nullable = true) Boolean createLogin) {}

    public record FamilyContactResponse(UUID id, String name, String phone, String relationship, boolean receivesAlerts,
                                        @Schema(description = "true when the contact has a FAMILY login") boolean hasLogin,
                                        Instant createdAt) {}

    @Schema(description = "`initialPin` is set only when a new FAMILY login was created; it is shown only this once.")
    public record CreatedFamilyContact(FamilyContactResponse contact,
                                       @Schema(nullable = true, example = "093417") String initialPin) {}
}
