package com.yoshin.alert.service.rules;

import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import com.yoshin.alert.service.AlertThresholds;
import com.yoshin.checkin.domain.CheckIn;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * FR-8: heart rate or systolic pressure outside the clinician-set range
 * ({@code heartRateMin/Max}, {@code systolicMin/Max}). One WATCH alert per check-in listing every violation.
 */
@Component
public class VitalOutOfRangeRule implements AlertRule {

    @Override
    public AlertType type() {
        return AlertType.VITAL_OUT_OF_RANGE;
    }

    @Override
    public Set<RuleTrigger> triggers() {
        return Set.of(RuleTrigger.CHECK_IN);
    }

    @Override
    public boolean dedupeWhileActive() {
        return false;
    }

    @Override
    public Optional<AlertCandidate> evaluate(RuleContext ctx) {
        CheckIn c = ctx.triggeringCheckIn();
        if (c == null) {
            return Optional.empty();
        }
        AlertThresholds t = ctx.thresholds();
        List<Map<String, Object>> violations = new ArrayList<>();
        check(violations, "heartRate", c.getHeartRate(), t.get(AlertSettingKey.HEART_RATE_MIN), t.get(AlertSettingKey.HEART_RATE_MAX));
        check(violations, "systolic", c.getSystolic(), t.get(AlertSettingKey.SYSTOLIC_MIN), t.get(AlertSettingKey.SYSTOLIC_MAX));
        if (violations.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new AlertCandidate(type(), AlertSeverity.WATCH, "alert.vitalOutOfRange",
                Map.of("violations", violations), c.getId()));
    }

    private static void check(List<Map<String, Object>> out, String vital, Short value, OptionalInt min, OptionalInt max) {
        if (value == null) {
            return;
        }
        if (max.isPresent() && value > max.getAsInt()) {
            out.add(violation(vital, value, "ABOVE", max.getAsInt()));
        } else if (min.isPresent() && value < min.getAsInt()) {
            out.add(violation(vital, value, "BELOW", min.getAsInt()));
        }
    }

    private static Map<String, Object> violation(String vital, int value, String direction, int limit) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("vital", vital);
        v.put("value", value);
        v.put("direction", direction);
        v.put("limit", limit);
        return v;
    }
}
