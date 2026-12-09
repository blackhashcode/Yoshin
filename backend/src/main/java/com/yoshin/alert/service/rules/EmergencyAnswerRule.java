package com.yoshin.alert.service.rules;

import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import com.yoshin.checkin.domain.CheckIn;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/** FR-8: an emergency answer in a check-in is always HIGH. Emergency = chest pain or severe breathlessness. */
@Component
public class EmergencyAnswerRule implements AlertRule {

    @Override
    public AlertType type() {
        return AlertType.EMERGENCY_ANSWER;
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
        if (c == null || !c.isEmergencyFlag()) {
            return Optional.empty();
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("chestPain", c.isChestPain());
        details.put("breathlessness", c.getBreathlessness().name());
        details.put("pain", c.getPain());
        return Optional.of(new AlertCandidate(type(), AlertSeverity.HIGH, "alert.emergencyAnswer", details, c.getId()));
    }
}
