package com.yoshin.alert.service.rules;

import com.yoshin.alert.domain.AlertType;
import java.util.Optional;
import java.util.Set;

/**
 * One alert rule (strategy pattern). To add a rule, implement this as a Spring {@code @Component};
 * the engine picks it up automatically. Read thresholds from {@link RuleContext#thresholds()} and return
 * empty when a threshold you need is not configured.
 */
public interface AlertRule {

    AlertType type();

    Set<RuleTrigger> triggers();

    /**
     * {@code true} for state-like rules (missed check-in, missed doses, worsening trend): no new alert while
     * one of the same type is still OPEN or ACKNOWLEDGED. {@code false} for event rules where every
     * occurrence matters (emergency answer, out-of-range vitals).
     */
    boolean dedupeWhileActive();

    Optional<AlertCandidate> evaluate(RuleContext context);
}
