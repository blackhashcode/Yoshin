package com.yoshin.patient.api;

import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.patient.api.CarePlanDtos.CreatedFamilyContact;
import com.yoshin.patient.api.CarePlanDtos.FamilyContactRequest;
import com.yoshin.patient.api.CarePlanDtos.FamilyContactResponse;
import com.yoshin.patient.api.CarePlanDtos.MedicationRequest;
import com.yoshin.patient.api.CarePlanDtos.MedicationResponse;
import com.yoshin.patient.service.CarePlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/patients/{patientId}")
@Tag(name = "Clinician: care plan", description = "Medications, exercise plan and family contacts of my patients")
@ApiResponse(responseCode = "401", description = "Missing or invalid token",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Not a CLINICIAN, or not this clinician's patient",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "404", description = "No such patient (or medication)",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
public class CarePlanController {

    private static final String MEDICATION_EXAMPLE = """
            {"name":"Aspirin","dose":"75 mg","instructions":"After breakfast","active":true,
             "schedules":[{"timeOfDay":"08:00","daysOfWeek":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"]}]}""";
    private static final String MEDICATION_RESPONSE_EXAMPLE = """
            {"id":"2c7d...","name":"Aspirin","dose":"75 mg","instructions":"After breakfast","active":true,
             "schedules":[{"id":"3d9e...","timeOfDay":"08:00","daysOfWeek":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"]}],
             "updatedAt":"2026-12-09T05:00:00Z"}""";

    private static final String PAGE_START = "{\"content\":[";
    private static final String PAGE_END = "],\"page\":0,\"size\":20,\"totalElements\":1,\"totalPages\":1}";
    private static final String CONTACT_EXAMPLE = """
            {"id":"8e4b...","name":"Sumi Uddin","phone":"+8801710000001","relationship":"Daughter",
             "receivesAlerts":true,"hasLogin":true,"createdAt":"2026-12-09T05:00:00Z"}""";

    private final CarePlanService service;

    public CarePlanController(CarePlanService service) {
        this.service = service;
    }

    @GetMapping("/medications")
    @Operation(summary = "A patient's medications with schedules")
    @ApiResponse(responseCode = "200", description = "A page of medications",
            content = @Content(examples = @ExampleObject(value = PAGE_START + MEDICATION_RESPONSE_EXAMPLE + PAGE_END)))
    public PageResponse<MedicationResponse> medications(
            @Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user, @PathVariable UUID patientId,
            @ParameterObject @PageableDefault(size = 50, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        return service.medications(user, patientId, pageable);
    }

    @PostMapping("/medications")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a medication",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = MEDICATION_EXAMPLE))))
    @ApiResponse(responseCode = "201", description = "Added", content = @Content(examples = @ExampleObject(value = MEDICATION_RESPONSE_EXAMPLE)))
    @ApiResponse(responseCode = "400", description = "Validation failed (e.g. two schedules at the same time)",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public MedicationResponse addMedication(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                            @PathVariable UUID patientId, @Valid @RequestBody MedicationRequest request) {
        return service.addMedication(user, patientId, request);
    }

    @PutMapping("/medications/{medicationId}")
    @Operation(summary = "Update a medication and its schedules",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {"name":"Aspirin","dose":"150 mg","instructions":"After breakfast","active":true,
                     "schedules":[{"id":"3d9e7f10-2b4c-4a6d-8e1f-5a7b9c0d2e34","timeOfDay":"09:00","daysOfWeek":["SUNDAY"]},
                                  {"timeOfDay":"21:00","daysOfWeek":["SUNDAY"]}]}"""))),
            description = "Include a schedule's `id` to keep it (its dose history stays linked); schedules not listed are removed.")
    @ApiResponse(responseCode = "200", description = "Updated", content = @Content(examples = @ExampleObject(value = MEDICATION_RESPONSE_EXAMPLE)))
    @ApiResponse(responseCode = "400", description = "Validation failed or a schedule id from another medication",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public MedicationResponse updateMedication(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                               @PathVariable UUID patientId, @PathVariable UUID medicationId,
                                               @Valid @RequestBody MedicationRequest request) {
        return service.updateMedication(user, patientId, medicationId, request);
    }

    @DeleteMapping("/medications/{medicationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a medication", description = "Soft delete: the app drops it on the next sync; dose history is kept.")
    @ApiResponse(responseCode = "204", description = "Removed")
    public void deleteMedication(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                 @PathVariable UUID patientId, @PathVariable UUID medicationId) {
        service.deleteMedication(user, patientId, medicationId);
    }

    @GetMapping("/family-contacts")
    @Operation(summary = "A patient's family contacts")
    @ApiResponse(responseCode = "200", description = "A page of contacts",
            content = @Content(examples = @ExampleObject(value = PAGE_START + CONTACT_EXAMPLE + PAGE_END)))
    public PageResponse<FamilyContactResponse> contacts(
            @Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user, @PathVariable UUID patientId,
            @ParameterObject @PageableDefault(size = 50, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        return service.contacts(user, patientId, pageable);
    }

    @PostMapping("/family-contacts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a family contact",
            description = "With `createLogin: true` the contact gets a FAMILY app login (random PIN, returned once) "
                    + "or is linked to the existing FAMILY account with that phone.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {"name":"Sumi Uddin","phone":"+8801710000001","relationship":"Daughter","receivesAlerts":true,"createLogin":true}"""))))
    @ApiResponse(responseCode = "201", description = "Added", content = @Content(examples = @ExampleObject(value = """
            {"contact":{"id":"8e4b...","name":"Sumi Uddin","phone":"+8801710000001","relationship":"Daughter",
             "receivesAlerts":true,"hasLogin":true,"createdAt":"2026-12-09T05:00:00Z"},"initialPin":"093417"}""")))
    @ApiResponse(responseCode = "409", description = "Contact with this phone already exists, or the phone belongs to a non-family account",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public CreatedFamilyContact addContact(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                           @PathVariable UUID patientId, @Valid @RequestBody FamilyContactRequest request) {
        return service.addContact(user, patientId, request);
    }
}
