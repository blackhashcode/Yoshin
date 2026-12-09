package com.yoshin.common.web;

import com.yoshin.common.error.BadRequestException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Checks timestamps recorded on the device. Records may be days old (offline mode), but not in the future
 * beyond a small allowance for phone clock drift.
 */
@Component
public class ClientTimestamps {

    public static final Duration MAX_CLOCK_SKEW = Duration.ofMinutes(5);

    private final Clock clock;

    public ClientTimestamps(Clock clock) {
        this.clock = clock;
    }

    public void requireNotInFuture(String field, Instant value) {
        if (value.isAfter(clock.instant().plus(MAX_CLOCK_SKEW))) {
            throw new BadRequestException(field + " is in the future; check the device clock");
        }
    }
}
