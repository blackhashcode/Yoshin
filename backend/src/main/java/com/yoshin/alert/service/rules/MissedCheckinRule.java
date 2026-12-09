package com.yoshin.alert.service.rules;

import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * FR-8: no check-in for {@code missedCheckinHours}. A patient who never checked in is measured from when
 * their record was created, so new patients are not flagged immediately.
 */
@Component
public class MissedCheckinRule implements AlertRule {

    @Override
    public AlertType type() {
        return AlertType.MISSED_CHECKIN;
    }

    @Override
    public Set<RuleTrigger> triggers() {
        return Set.of(RuleTrigger.SCHEDULED);
    }

    @Override
    public boolean dedupeWhileActive() {
        return true;
    }

    @Override
    public Optional<AlertCandidate> evaluate(RuleContext ctx) {
        OptionalInt hours = ctx.thresholds().get(AlertSettingKey.MISSED_CHECKIN_HOURS);
        if (hours.isEmpty()) {
            return Optional.empty();
        }
        Instant since = ctx.lastCheckInAt() != null ? ctx.lastCheckInAt() : ctx.patient().getCreatedAt();
        if (since == null || Duration.between(since, ctx.now()).compareTo(Duration.ofHours(hours.getAsInt())) < 0) {
            return Optional.empty();
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("lastCheckInAt", ctx.lastCheckInAt() == null ? null : ctx.lastCheckInAt().toString());
        details.put("hoursSince", Duration.between(since, ctx.now()).toHours());
        details.put("thresholdHours", hours.getAsInt());
        return Optional.of(new AlertCandidate(type(), AlertSeverity.WATCH, "alert.missedCheckin", details, null));
    }
}
