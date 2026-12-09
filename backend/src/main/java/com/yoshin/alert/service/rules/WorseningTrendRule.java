package com.yoshin.alert.service.rules;

import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import com.yoshin.checkin.domain.CheckIn;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.ToIntFunction;
import org.springframework.stereotype.Component;

/**
 * FR-8: a symptom got worse on each of the last {@code worseningDays} consecutive days.
 *
 * <p>Uses the latest check-in of each local calendar day (patient timezone). With worseningDays = 3 it needs
 * 4 check-ins on 4 consecutive days ending today, where pain, breathlessness or fatigue is strictly worse each
 * day than the day before. A missing day breaks the streak.
 */
@Component
public class WorseningTrendRule implements AlertRule {

    private static final Map<String, ToIntFunction<CheckIn>> SYMPTOMS = Map.of(
            "pain", CheckIn::getPain,
            "breathlessness", c -> c.getBreathlessness().ordinal(),
            "fatigue", c -> c.getFatigue().ordinal());

    @Override
    public AlertType type() {
        return AlertType.WORSENING_TREND;
    }

    @Override
    public Set<RuleTrigger> triggers() {
        return Set.of(RuleTrigger.CHECK_IN);
    }

    @Override
    public boolean dedupeWhileActive() {
        return true;
    }

    @Override
    public Optional<AlertCandidate> evaluate(RuleContext ctx) {
        OptionalInt days = ctx.thresholds().get(AlertSettingKey.WORSENING_DAYS);
        CheckIn latest = ctx.triggeringCheckIn();
        if (days.isEmpty() || days.getAsInt() < 1 || latest == null) {
            return Optional.empty();
        }
        ZoneId zone = ctx.patient().zoneId();

        // latest check-in per local day
        TreeMap<LocalDate, CheckIn> perDay = new TreeMap<>();
        for (CheckIn c : ctx.recentCheckIns()) {
            perDay.merge(c.getCheckedInAt().atZone(zone).toLocalDate(), c,
                    (a, b) -> a.getCheckedInAt().isAfter(b.getCheckedInAt()) ? a : b);
        }

        int needed = days.getAsInt() + 1;
        LocalDate end = latest.getCheckedInAt().atZone(zone).toLocalDate();
        List<CheckIn> streak = new ArrayList<>(needed);
        for (int i = needed - 1; i >= 0; i--) {
            CheckIn c = perDay.get(end.minusDays(i));
            if (c == null) {
                return Optional.empty(); // a missing day breaks the streak
            }
            streak.add(c);
        }

        List<String> worsened = SYMPTOMS.entrySet().stream()
                .filter(e -> strictlyIncreasing(streak, e.getValue()))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
        if (worsened.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("days", days.getAsInt());
        details.put("symptoms", worsened);
        details.put("from", end.minusDays(needed - 1L).toString());
        details.put("to", end.toString());
        return Optional.of(new AlertCandidate(type(), AlertSeverity.WATCH, "alert.worseningTrend", details, latest.getId()));
    }

    private static boolean strictlyIncreasing(List<CheckIn> streak, ToIntFunction<CheckIn> metric) {
        for (int i = 1; i < streak.size(); i++) {
            if (metric.applyAsInt(streak.get(i)) <= metric.applyAsInt(streak.get(i - 1))) {
                return false;
            }
        }
        return true;
    }
}
