package com.yoshin.alert.service.rules;

import static com.yoshin.alert.service.rules.RuleFixtures.NOW;
import static com.yoshin.alert.service.rules.RuleFixtures.checkIn;
import static com.yoshin.alert.service.rules.RuleFixtures.context;
import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.domain.SymptomLevel;
import org.junit.jupiter.api.Test;

class EmergencyAnswerRuleTest {

    final EmergencyAnswerRule rule = new EmergencyAnswerRule();

    @Test
    void triggersHighOnChestPain() {
        CheckIn c = checkIn(NOW).chestPain(true).build();

        var alert = rule.evaluate(context().checkIn(c).build());

        assertThat(alert).hasValueSatisfying(a -> {
            assertThat(a.type()).isEqualTo(AlertType.EMERGENCY_ANSWER);
            assertThat(a.severity()).isEqualTo(AlertSeverity.HIGH);
            assertThat(a.sourceCheckInId()).isEqualTo(c.getId());
            assertThat(a.details()).containsEntry("chestPain", true);
        });
    }

    @Test
    void triggersHighOnSevereBreathlessness() {
        CheckIn c = checkIn(NOW).breathlessness(SymptomLevel.SEVERE).build();

        assertThat(rule.evaluate(context().checkIn(c).build()))
                .hasValueSatisfying(a -> assertThat(a.severity()).isEqualTo(AlertSeverity.HIGH));
    }

    @Test
    void doesNotTriggerOnNonEmergencyAnswers() {
        CheckIn c = checkIn(NOW).pain(9).breathlessness(SymptomLevel.MILD).fatigue(SymptomLevel.SEVERE).build();

        assertThat(rule.evaluate(context().checkIn(c).build())).isEmpty();
    }

    @Test
    void doesNotTriggerWithoutACheckIn() {
        assertThat(rule.evaluate(context().build())).isEmpty();
    }

    @Test
    void runsOnCheckInOnlyAndEveryOccurrenceCounts() {
        assertThat(rule.triggers()).containsExactly(RuleTrigger.CHECK_IN);
        assertThat(rule.dedupeWhileActive()).isFalse();
    }
}
