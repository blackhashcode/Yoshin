package com.yoshin.patient.api;

import com.yoshin.auth.security.CurrentUser;
import com.yoshin.checkin.api.CheckInDtos.CheckInResponse;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.patient.api.PatientDtos.PatientDetail;
import com.yoshin.patient.api.PatientDtos.PatientSummary;
import com.yoshin.patient.api.PatientDtos.RegisterPatientRequest;
import com.yoshin.patient.api.PatientDtos.RegisteredPatient;
import com.yoshin.patient.api.PatientDtos.TrendMetric;
import com.yoshin.patient.api.PatientDtos.TrendResponse;
import com.yoshin.patient.api.PatientDtos.UpdatePatientRequest;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.service.ClinicianPatientService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/patients")
@Tag(name = "Clinician: patients", description = "Assigned patients only; another clinician's patient is 403")
@ApiResponse(responseCode = "401", description = "Missing or invalid token",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Not a CLINICIAN, or not this clinician's patient",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
public class ClinicianPatientController {

    private static final String PAGE_START = "{\"content\":[";
    private static final String PAGE_END = "],\"page\":0,\"size\":20,\"totalElements\":1,\"totalPages\":1}";
    private static final String DETAIL_EXAMPLE = """
            {"id":"18408cbf-c79b-dd7b-bf24-4396d4af1a57","displayName":"Rahim Uddin","phone":"+8801700000001",
            "preferredLanguage":"BN","dateOfBirth":"1961-04-12","sex":"MALE","surgeryType":"CABG","surgeryDate":"2026-11-02",
            "dischargeDate":"2026-11-09","emergencyPhone":"+8801710000001","timezone":"Asia/Dhaka","riskLevel":"WATCH",
            "assignedClinicianId":"9c0f...","assignedClinicianName":"Dr. Amina Rahman","createdAt":"2026-11-09T05:00:00Z",
            "stats":{"lastCheckInAt":"2026-12-09T03:15:00Z","checkInsLast7Days":6,"dosesDue":14,"dosesTaken":12,
            "medicationAdherence":0.857,"exerciseSessionsCompleted":3,"exerciseSessionsPlanned":5,"openAlerts":{"HIGH":0,"WATCH":1}}}""";
    private static final String CHECK_IN_EXAMPLE = """
            {"id":"6f1c2b8e-3d0a-4b7e-9f2a-1c5d8e7a9b10","patientId":"18408cbf-c79b-dd7b-bf24-4396d4af1a57",
             "checkedInAt":"2026-12-09T03:15:00Z","pain":2,"breathlessness":"MILD","fatigue":"NONE","heartRate":76,
             "systolic":128,"diastolic":82,"chestPain":false,"emergencyFlag":false,"notes":null,"source":"APP",
             "createdAt":"2026-12-09T03:15:02Z"}""";

    private final ClinicianPatientService service;

    public ClinicianPatientController(ClinicianPatientService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List my patients",
            description = "Default order: risk (HIGH first), then longest since last check-in (never checked in first). "
                    + "`sort` keys: risk, lastCheckInAt, name, surgeryDate, dischargeDate (e.g. `sort=name,asc`).")
    @ApiResponse(responseCode = "200", description = "A page of patients", content = @Content(examples = @ExampleObject(value = """
            {"content":[{"id":"18408cbf-c79b-dd7b-bf24-4396d4af1a57","displayName":"Rahim Uddin","phone":"+8801700000001",
            "riskLevel":"HIGH","surgeryType":"CABG","surgeryDate":"2026-11-02","dischargeDate":"2026-11-09",
            "lastCheckInAt":"2026-12-09T03:15:00Z","openAlerts":2}],"page":0,"size":20,"totalElements":1,"totalPages":1}""")))
    public PageResponse<PatientSummary> list(
            @Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @Parameter(description = "Only this risk level") @RequestParam(required = false) RiskLevel risk,
            @Parameter(description = "Search in name, phone or patient id", example = "rahim") @RequestParam(required = false) String q,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return service.list(user, risk, q, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a patient",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {"displayName":"Karim Ali","phone":"+8801700000099","preferredLanguage":"BN","dateOfBirth":"1958-02-20",
                     "sex":"MALE","surgeryType":"PCI","surgeryDate":"2026-11-20","dischargeDate":"2026-11-24",
                     "emergencyPhone":"+8801710000099","timezone":"Asia/Dhaka"}"""))),
            description = "Creates the patient's app login and assigns the patient to me. The response contains a "
                    + "random 6-digit PIN, shown only this once.")
    @ApiResponse(responseCode = "201", description = "Registered", content = @Content(examples = @ExampleObject(value = """
            {"patient":{"id":"5b1d...","displayName":"Karim Ali","phone":"+8801700000099","riskLevel":"STABLE","...":"..."},
             "initialPin":"482913"}""")))
    @ApiResponse(responseCode = "400", description = "Validation failed",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Phone already used by an account",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public RegisteredPatient register(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                      @Valid @RequestBody RegisterPatientRequest request) {
        return service.register(user, request);
    }

    @GetMapping("/{patientId}")
    @Operation(summary = "Patient detail with 7-day stats",
            description = "Profile plus last check-in, check-ins, medication adherence and exercise completion over "
                    + "the last 7 days, and open alerts by severity.")
    @ApiResponse(responseCode = "200", description = "Detail", content = @Content(examples = @ExampleObject(value = DETAIL_EXAMPLE)))
    @ApiResponse(responseCode = "404", description = "No such patient",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public PatientDetail get(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                             @PathVariable UUID patientId) {
        return service.get(user, patientId);
    }

    @PutMapping("/{patientId}")
    @Operation(summary = "Update a patient's profile", description = "Replaces all profile fields.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {"displayName":"Rahim Uddin","phone":"+8801700000001","preferredLanguage":"BN","dateOfBirth":"1961-04-12",
                     "sex":"MALE","surgeryType":"CABG","surgeryDate":"2026-11-02","dischargeDate":"2026-11-09",
                     "emergencyPhone":"+8801710000001","timezone":"Asia/Dhaka"}"""))))
    @ApiResponse(responseCode = "200", description = "Updated detail", content = @Content(examples = @ExampleObject(value = DETAIL_EXAMPLE)))
    @ApiResponse(responseCode = "400", description = "Validation failed (e.g. unknown timezone, discharge before surgery)",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Phone already used by another account",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public PatientDetail update(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                @PathVariable UUID patientId, @Valid @RequestBody UpdatePatientRequest request) {
        return service.update(user, patientId, request);
    }

    @GetMapping("/{patientId}/check-ins")
    @Operation(summary = "A patient's check-in history", description = "Newest first by default.")
    @ApiResponse(responseCode = "200", description = "A page of check-ins",
            content = @Content(examples = @ExampleObject(value = PAGE_START + CHECK_IN_EXAMPLE + PAGE_END)))
    public PageResponse<CheckInResponse> checkIns(
            @Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID patientId,
            @Parameter(example = "2026-11-01T00:00:00Z") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @Parameter(example = "2026-12-10T00:00:00Z") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @ParameterObject @PageableDefault(sort = "checkedInAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.checkIns(user, patientId, from, to, pageable);
    }

    @GetMapping("/{patientId}/trends")
    @Operation(summary = "Time series for charts",
            description = "One point per check-in in the last `days` days, oldest first. Without `metric`, each point "
                    + "has every value. Breathlessness and fatigue are 0 = NONE, 1 = MILD, 2 = SEVERE.")
    @ApiResponse(responseCode = "200", description = "Points", content = @Content(examples = @ExampleObject(value = """
            {"metric":"BLOOD_PRESSURE","days":30,"points":[{"at":"2026-12-08T03:10:00Z","values":{"systolic":128,"diastolic":82}},
            {"at":"2026-12-09T03:15:00Z","values":{"systolic":135,"diastolic":85}}]}""")))
    @ApiResponse(responseCode = "400", description = "days outside 1–365 or unknown metric",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public TrendResponse trends(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                @PathVariable UUID patientId,
                                @RequestParam(required = false) TrendMetric metric,
                                @Parameter(description = "1–365") @RequestParam(defaultValue = "30") int days) {
        return service.trends(user, patientId, metric, days);
    }
}
