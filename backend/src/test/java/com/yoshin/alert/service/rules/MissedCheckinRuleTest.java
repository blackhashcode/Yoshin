package com.yoshin.alert.service.rules;

import static com.yoshin.alert.service.rules.RuleFixtures.NOW;
import static com.yoshin.alert.service.rules.RuleFixtures.context;
import static com.yoshin.alert.service.rules.RuleFixtures.defaultsWithout;
import static com.yoshin.alert.service.rules.RuleFixtures.patient;
import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/** missedCheckinHours = 36 in the defaults. */
class MissedCheckinRuleTest {

    final MissedCheckinRule rule = new MissedCheckinRule();

    @Test
    void triggersWhenTheLastCheckInIsOlderThanTheThreshold() {
        var ctx = context().lastCheckInAt(NOW.minus(Duration.ofHours(36))).build();

        assertThat(rule.evaluate(ctx)).hasValueSatisfying(a -> {
            assertThat(a.type()).isEqualTo(AlertType.MISSED_CHECKIN);
            assertThat(a.severity()).isEqualTo(AlertSeverity.WATCH);
            assertThat(a.details()).containsEntry("hoursSince", 36L).containsEntry("thresholdHours", 36);
        });
    }

    @Test
    void doesNotTriggerBeforeTheThreshold() {
        var ctx = context().lastCheckInAt(NOW.minus(Duration.ofHours(35).plusMinutes(59))).build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void triggersForAPatientWhoNeverCheckedInOnceTheThresholdPassedSinceRegistration() {
        var ctx = context().patient(patient(NOW.minus(Duration.ofHours(40)))).lastCheckInAt(null).build();

        assertThat(rule.evaluate(ctx))
                .hasValueSatisfying(a -> assertThat(a.details()).containsEntry("lastCheckInAt", null));
    }

    @Test
    void doesNotTriggerForANewlyRegisteredPatient() {
        var ctx = context().patient(patient(NOW.minus(Duration.ofHours(2)))).lastCheckInAt(null).build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void doesNotTriggerWhenNotConfigured() {
        var ctx = context().thresholds(defaultsWithout(AlertSettingKey.MISSED_CHECKIN_HOURS))
                .lastCheckInAt(NOW.minus(Duration.ofDays(10))).build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void runsOnTheScheduleAndDoesNotRepeatWhileActive() {
        assertThat(rule.triggers()).containsExactly(RuleTrigger.SCHEDULED);
        assertThat(rule.dedupeWhileActive()).isTrue();
    }
}
