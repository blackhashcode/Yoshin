package com.yoshin.alert.service;

import com.yoshin.alert.api.AlertDtos.AlertResponse;
import com.yoshin.alert.domain.Alert;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/** Entity → DTO for alerts; used by every module that returns alerts. */
@Component
public class AlertMapper {

    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};

    private final ObjectMapper json;

    public AlertMapper(ObjectMapper json) {
        this.json = json;
    }

    public AlertResponse toResponse(Alert a) {
        return new AlertResponse(a.getId(), a.getPatientId(), a.getType(), a.getSeverity(), a.getMessageKey(),
                json.readValue(a.getDetails(), MAP), a.getStatus(), a.getSourceCheckInId(), a.getCreatedAt(),
                a.getAcknowledgedAt(), a.getResolvedAt(), a.getResolutionNote());
    }
}
