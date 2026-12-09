package com.yoshin.alert.api;

import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.domain.AlertType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public final class AlertDtos {

    private AlertDtos() {}

    @Schema(description = "An alert. Render `messageKey` in the user's language; `details` holds rule-specific facts.")
    public record AlertResponse(
            UUID id,
            UUID patientId,
            AlertType type,
            AlertSeverity severity,
            @Schema(example = "alert.vitalOutOfRange") String messageKey,
            @Schema(example = "{\"violations\":[{\"vital\":\"systolic\",\"value\":172,\"direction\":\"ABOVE\",\"limit\":160}]}")
            Map<String, Object> details,
            AlertStatus status,
            UUID sourceCheckInId,
            Instant createdAt,
            Instant acknowledgedAt,
            Instant resolvedAt,
            String resolutionNote) {}

    @Schema(description = "An alert in the signed-in user's inbox")
    public record InboxAlertResponse(AlertResponse alert, @Schema(description = "null = unread") Instant readAt) {}
}
