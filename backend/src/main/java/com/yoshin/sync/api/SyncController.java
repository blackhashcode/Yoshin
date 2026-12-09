package com.yoshin.sync.api;

import com.yoshin.auth.security.CurrentUser;
import com.yoshin.sync.api.SyncDtos.PullResponse;
import com.yoshin.sync.api.SyncDtos.PushRequest;
import com.yoshin.sync.api.SyncDtos.PushResponse;
import com.yoshin.sync.service.SyncPullService;
import com.yoshin.sync.service.SyncPushService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sync")
@Tag(name = "Offline sync", description = "Batch upload of offline records and incremental download (mobile)")
public class SyncController {

    private final SyncPushService push;
    private final SyncPullService pull;

    public SyncController(SyncPushService push, SyncPullService pull) {
        this.push = push;
        this.pull = pull;
    }

    @PostMapping("/push")
    @Operation(summary = "Upload offline records (PATIENT)",
            description = "Each item is stored on its own: invalid items are listed in `rejected`, the rest are "
                    + "stored. Sending an item again is safe. Check-ins run the alert rules as if sent online.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples =
            @ExampleObject(value = """
                    {"checkIns":[{"id":"6f1c2b8e-3d0a-4b7e-9f2a-1c5d8e7a9b10","checkedInAt":"2026-12-09T03:15:00Z",
                    "pain":2,"breathlessness":"MILD","fatigue":"NONE","heartRate":76,"systolic":128,"diastolic":82,
                    "chestPain":false}],
                    "medicationLogs":[{"id":"0b8f3c1e-55aa-4e0e-8c51-7d2f3e9a1b22",
                    "medicationScheduleId":"3d9e7f10-2b4c-4a6d-8e1f-5a7b9c0d2e34","scheduledFor":"2026-12-09T02:00:00Z",
                    "taken":true,"loggedAt":"2026-12-09T02:10:00Z"}],
                    "exerciseSessions":[]}"""))))
    @ApiResponse(responseCode = "200", description = "Per-item result", content = @Content(examples = @ExampleObject(value = """
            {"accepted":["6f1c2b8e-3d0a-4b7e-9f2a-1c5d8e7a9b10"],
             "rejected":[{"id":"0b8f3c1e-55aa-4e0e-8c51-7d2f3e9a1b22","reason":"medicationLog: Medication schedule 3d9e7f10-2b4c-4a6d-8e1f-5a7b9c0d2e34 not found"}],
             "serverTime":"2026-12-09T10:00:00Z"}""")))
    @ApiResponse(responseCode = "400", description = "Malformed JSON or more than 500 items in a list",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public PushResponse push(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                             @Valid @RequestBody PushRequest request) {
        return push.push(user.patientId(), request);
    }

    @GetMapping("/pull")
    @Operation(summary = "Download changes (PATIENT, FAMILY)",
            description = "Without `since`: a full snapshot (current profile, medications and plan, plus 90 days of "
                    + "history). With `since`: rows changed after it, including soft deletes (`deletedAt` set). The last "
                    + "60 s before `since` are repeated; upsert by id. FAMILY users get only alerts of linked patients.")
    @ApiResponse(responseCode = "200", description = "Changes and the next watermark", content = @Content(examples = @ExampleObject(value = """
            {"changes":{"patients":[],"medications":[],"medicationSchedules":[],"medicationLogs":[],
             "checkIns":[{"id":"6f1c2b8e-3d0a-4b7e-9f2a-1c5d8e7a9b10","checkedInAt":"2026-12-09T03:15:00Z","pain":2,
             "breathlessness":"MILD","fatigue":"NONE","heartRate":76,"systolic":128,"diastolic":82,"chestPain":false,
             "emergencyFlag":false,"notes":null,"source":"APP","updatedAt":"2026-12-09T03:16:02Z","deletedAt":null}],
             "exercisePlans":[],"exerciseSessions":[],"alerts":[]},
             "serverTime":"2026-12-09T10:00:00Z"}""")))
    public PullResponse pull(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
                             @Parameter(description = "`serverTime` from the previous pull; omit for a full snapshot",
                                     example = "2026-12-09T09:45:00Z")
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant since) {
        return pull.pull(user, since);
    }
}
