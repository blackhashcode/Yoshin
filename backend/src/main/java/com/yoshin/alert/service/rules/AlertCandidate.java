package com.yoshin.alert.service.rules;

import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import java.util.Map;
import java.util.UUID;

/** What a rule wants raised. The engine decides whether it becomes an alert (deduplication). */
public record AlertCandidate(AlertType type, AlertSeverity severity, String messageKey,
                             Map<String, Object> details, UUID sourceCheckInId) {}
