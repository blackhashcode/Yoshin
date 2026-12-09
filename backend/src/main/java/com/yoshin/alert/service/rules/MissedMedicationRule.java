package com.yoshin.alert.service.rules;

import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * FR-8: the most recent {@code missedDosesInRow} due doses were all missed, across all of the patient's
 * medications. A dose counts as missed when it was logged as not taken, or when nothing was logged and the
 * grace period after its time has passed.
 */
@Component
public class MissedMedicationRule implements AlertRule {

    @Override
    public AlertType type() {
        return AlertType.MISSED_MEDICATION;
    }

    @Override
    public Set<RuleTrigger> triggers() {
        return Set.of(RuleTrigger.SCHEDULED, RuleTrigger.MEDICATION_LOG);
    }

    @Override
    public boolean dedupeWhileActive() {
        return true;
    }

    @Override
    public Optional<AlertCandidate> evaluate(RuleContext ctx) {
        OptionalInt threshold = ctx.thresholds().get(AlertSettingKey.MISSED_DOSES_IN_ROW);
        if (threshold.isEmpty() || threshold.getAsInt() < 1) {
            return Optional.empty();
        }
        int inRow = 0;
        for (DoseSlot dose : ctx.recentDoses()) {   // most recent first
            if (!dose.missed()) {
                break;
            }
            inRow++;
        }
        if (inRow < threshold.getAsInt()) {
            return Optional.empty();
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("missedInRow", inRow);
        details.put("threshold", threshold.getAsInt());
        details.put("lastMissedAt", ctx.recentDoses().getFirst().scheduledFor().toString());
        return Optional.of(new AlertCandidate(type(), AlertSeverity.WATCH, "alert.missedMedication", details, null));
    }
}
