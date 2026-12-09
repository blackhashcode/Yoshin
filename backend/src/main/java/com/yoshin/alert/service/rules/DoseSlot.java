package com.yoshin.alert.service.rules;

import java.time.Instant;
import java.util.UUID;

/**
 * One scheduled dose that is due. {@code taken} is {@code null} when nothing was logged for it
 * (counts as missed once the grace period has passed).
 */
public record DoseSlot(UUID scheduleId, Instant scheduledFor, Boolean taken) {

    public boolean missed() {
        return !Boolean.TRUE.equals(taken);
    }
}
