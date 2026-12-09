package com.yoshin.common.error;

import java.time.Duration;

/** Too many attempts (e.g. failed logins). Maps to 429 with a {@code Retry-After} header. */
public class TooManyRequestsException extends RuntimeException {

    private final Duration retryAfter;

    public TooManyRequestsException(String message, Duration retryAfter) {
        super(message);
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
