package com.yoshin.alert.service.rules;

import static com.yoshin.alert.service.rules.RuleFixtures.NOW;
import static com.yoshin.alert.service.rules.RuleFixtures.context;
import static com.yoshin.alert.service.rules.RuleFixtures.defaultsWithout;
import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** missedDosesInRow = 2 in the defaults. Doses are listed most recent first. */
class MissedMedicationRuleTest {

    final MissedMedicationRule rule = new MissedMedicationRule();

    static Instant hoursAgo(int h) {
        return NOW.minus(Duration.ofHours(h));
    }

    @Test
    void triggersOnTwoMissedDosesInARow() {
        var ctx = context().dose(hoursAgo(3), false).dose(hoursAgo(15), false).dose(hoursAgo(27), true).build();

        assertThat(rule.evaluate(ctx)).hasValueSatisfying(a -> {
            assertThat(a.type()).isEqualTo(AlertType.MISSED_MEDICATION);
            assertThat(a.severity()).isEqualTo(AlertSeverity.WATCH);
            assertThat(a.details()).containsEntry("missedInRow", 2);
        });
    }

    @Test
    void countsUnloggedDosesAsMissed() {
        var ctx = context().dose(hoursAgo(3), null).dose(hoursAgo(15), false).build();

        assertThat(rule.evaluate(ctx)).isPresent();
    }

    @Test
    void doesNotTriggerWhenTheLatestDoseWasTaken() {
        var ctx = context().dose(hoursAgo(3), true).dose(hoursAgo(15), false).dose(hoursAgo(27), false).build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void doesNotTriggerOnASingleMissedDose() {
        var ctx = context().dose(hoursAgo(3), false).dose(hoursAgo(15), true).build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void doesNotTriggerWithoutDoses() {
        assertThat(rule.evaluate(context().build())).isEmpty();
    }

    @Test
    void doesNotTriggerWhenNotConfigured() {
        var ctx = context().thresholds(defaultsWithout(AlertSettingKey.MISSED_DOSES_IN_ROW))
                .dose(hoursAgo(3), false).dose(hoursAgo(15), false).build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void runsOnTheScheduleAndWhenADoseIsLogged() {
        assertThat(rule.triggers()).containsExactlyInAnyOrder(RuleTrigger.SCHEDULED, RuleTrigger.MEDICATION_LOG);
        assertThat(rule.dedupeWhileActive()).isTrue();
    }
}
