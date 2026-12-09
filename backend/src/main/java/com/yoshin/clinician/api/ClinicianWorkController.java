package com.yoshin.clinician.api;

import com.yoshin.auth.security.CurrentUser;
import com.yoshin.clinician.api.ClinicianWorkDtos.CreateNoteRequest;
import com.yoshin.clinician.api.ClinicianWorkDtos.CreateTaskRequest;
import com.yoshin.clinician.api.ClinicianWorkDtos.DashboardSummary;
import com.yoshin.clinician.api.ClinicianWorkDtos.NoteResponse;
import com.yoshin.clinician.api.ClinicianWorkDtos.TaskResponse;
import com.yoshin.clinician.api.ClinicianWorkDtos.UpdateTaskRequest;
import com.yoshin.clinician.domain.TaskStatus;
import com.yoshin.clinician.service.ClinicianWorkService;
import com.yoshin.common.pagination.PageResponse;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Clinician: notes, tasks, dashboard")
@ApiResponse(responseCode = "401", description = "Missing or invalid token",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Not a CLINICIAN, or not this clinician's patient",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
public class ClinicianWorkController {

    private static final String TASK_EXAMPLE = """
            {"id":"4f2a...","patientId":"18408cbf-c79b-dd7b-bf24-4396d4af1a57","patientName":"Rahim Uddin",
             "title":"Call about missed doses","dueDate":"2026-12-12","status":"OPEN","completedAt":null,
             "overdue":false,"createdAt":"2026-12-09T05:00:00Z"}""";

    private static final String PAGE_START = "{\"content\":[";
    private static final String PAGE_END = "],\"page\":0,\"size\":20,\"totalElements\":1,\"totalPages\":1}";
    private static final String NOTE_EXAMPLE = """
            {"id":"9d3c...","patientId":"18408cbf-c79b-dd7b-bf24-4396d4af1a57","clinicianId":"9c0f...",
             "clinicianName":"Dr. Amina Rahman","body":"Reviewed BP log. Continue current dose; recheck in 1 week.",
             "createdAt":"2026-12-09T05:00:00Z"}""";

    private final ClinicianWorkService service;

    public ClinicianWorkController(ClinicianWorkService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/patients/{patientId}/notes")
    @Operation(summary = "A patient's clinical notes", description = "Newest first by default; notes by any clinician.")
    @ApiResponse(responseCode = "200", description = "A page of notes",
            content = @Content(examples = @ExampleObject(value = PAGE_START + NOTE_EXAMPLE + PAGE_END)))
    public PageResponse<NoteResponse> notes(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                            @PathVariable UUID patientId,
                                            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.notes(user, patientId, pageable);
    }

    @PostMapping("/api/v1/patients/{patientId}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a clinical note",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {"body":"Reviewed BP log. Continue current dose; recheck in 1 week."}"""))))
    @ApiResponse(responseCode = "201", description = "Added", content = @Content(examples = @ExampleObject(value = NOTE_EXAMPLE)))
    @ApiResponse(responseCode = "404", description = "No such patient",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public NoteResponse addNote(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                @PathVariable UUID patientId, @Valid @RequestBody CreateNoteRequest request) {
        return service.addNote(user, patientId, request);
    }

    @GetMapping("/api/v1/tasks")
    @Operation(summary = "My follow-up tasks", description = "Earliest due first by default.")
    @ApiResponse(responseCode = "200", description = "A page of tasks",
            content = @Content(examples = @ExampleObject(value = PAGE_START + TASK_EXAMPLE + PAGE_END)))
    public PageResponse<TaskResponse> tasks(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                            @RequestParam(required = false) TaskStatus status,
                                            @RequestParam(required = false) UUID patientId,
                                            @ParameterObject @PageableDefault(sort = "dueDate", direction = Sort.Direction.ASC) Pageable pageable) {
        return service.tasks(user, status, patientId, pageable);
    }

    @PostMapping("/api/v1/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a follow-up task for one of my patients",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {"patientId":"18408cbf-c79b-dd7b-bf24-4396d4af1a57","title":"Call about missed doses","dueDate":"2026-12-12"}"""))))
    @ApiResponse(responseCode = "201", description = "Created", content = @Content(examples = @ExampleObject(value = TASK_EXAMPLE)))
    @ApiResponse(responseCode = "404", description = "No such patient",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public TaskResponse addTask(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                @Valid @RequestBody CreateTaskRequest request) {
        return service.addTask(user, request);
    }

    @PatchMapping("/api/v1/tasks/{taskId}")
    @Operation(summary = "Update or complete one of my tasks",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {"status":"DONE"}"""))))
    @ApiResponse(responseCode = "200", description = "Updated", content = @Content(examples = @ExampleObject(value = TASK_EXAMPLE)))
    @ApiResponse(responseCode = "404", description = "No such task among mine",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public TaskResponse updateTask(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                                   @PathVariable UUID taskId, @Valid @RequestBody UpdateTaskRequest request) {
        return service.updateTask(user, taskId, request);
    }

    @GetMapping("/api/v1/dashboard/summary")
    @Operation(summary = "Dashboard counts for my patients",
            description = "\"Today\" is each patient's own calendar day; task due dates use the UTC date.")
    @ApiResponse(responseCode = "200", description = "Counts", content = @Content(examples = @ExampleObject(value = """
            {"patients":12,"byRisk":{"HIGH":2,"WATCH":3,"STABLE":7},"checkedInToday":8,"checkInRateToday":0.667,
             "missedToday":4,"openAlerts":{"HIGH":2,"WATCH":5},"openTasks":6,"overdueTasks":1}""")))
    public DashboardSummary summary(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user) {
        return service.summary(user);
    }
}
