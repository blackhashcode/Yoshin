package com.yoshin.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yoshin.common.error.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginAttemptLimiterTest {

    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-09T10:00:00Z");

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration d) { now = now.plus(d); }
    }

    final MutableClock clock = new MutableClock();
    final LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock, 3, Duration.ofMinutes(15));

    @Test
    void locksAfterMaxFailuresWithRetryAfter() {
        for (int i = 0; i < 3; i++) {
            limiter.checkAllowed("phone:+880");
            limiter.recordFailure("phone:+880");
            clock.advance(Duration.ofMinutes(1));
        }

        assertThatThrownBy(() -> limiter.checkAllowed("phone:+880"))
                .isInstanceOf(TooManyRequestsException.class)
                .satisfies(e -> assertThat(((TooManyRequestsException) e).getRetryAfter()).isEqualTo(Duration.ofMinutes(12)));
        assertThatCode(() -> limiter.checkAllowed("phone:+881")).doesNotThrowAnyException();
    }

    @Test
    void unlocksWhenOldFailuresLeaveTheWindow() {
        for (int i = 0; i < 3; i++) {
            limiter.recordFailure("k");
        }
        clock.advance(Duration.ofMinutes(15));

        assertThatCode(() -> limiter.checkAllowed("k")).doesNotThrowAnyException();
    }

    @Test
    void successResetsTheCount() {
        limiter.recordFailure("k");
        limiter.recordFailure("k");
        limiter.recordSuccess("k");
        limiter.recordFailure("k");

        assertThatCode(() -> limiter.checkAllowed("k")).doesNotThrowAnyException();
    }
}
