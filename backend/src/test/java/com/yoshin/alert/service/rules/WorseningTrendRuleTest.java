package com.yoshin.alert.service.rules;

import static com.yoshin.alert.service.rules.RuleFixtures.checkIn;
import static com.yoshin.alert.service.rules.RuleFixtures.context;
import static com.yoshin.alert.service.rules.RuleFixtures.daysAgo;
import static com.yoshin.alert.service.rules.RuleFixtures.defaultsWithout;
import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import com.yoshin.checkin.domain.SymptomLevel;
import java.util.List;
import org.junit.jupiter.api.Test;

/** worseningDays = 3 in the defaults: 4 daily check-ins, each worse than the one before. */
class WorseningTrendRuleTest {

    final WorseningTrendRule rule = new WorseningTrendRule();

    @Test
    void triggersWhenPainRisesOnThreeConsecutiveDays() {
        var ctx = context()
                .checkIn(checkIn(daysAgo(3, 9)).pain(2).build())
                .checkIn(checkIn(daysAgo(2, 9)).pain(3).build())
                .checkIn(checkIn(daysAgo(1, 9)).pain(5).build())
                .checkIn(checkIn(daysAgo(0, 9)).pain(6).build())
                .build();

        assertThat(rule.evaluate(ctx)).hasValueSatisfying(a -> {
            assertThat(a.type()).isEqualTo(AlertType.WORSENING_TREND);
            assertThat(a.severity()).isEqualTo(AlertSeverity.WATCH);
            assertThat(a.details().get("symptoms")).isEqualTo(List.of("pain"));
        });
    }

    @Test
    void triggersForCategoricalSymptoms() {
        var t = RuleFixtures.defaults();
        t.put(AlertSettingKey.WORSENING_DAYS, 2);
        var ctx = context().thresholds(t)
                .checkIn(checkIn(daysAgo(2, 9)).fatigue(SymptomLevel.NONE).build())
                .checkIn(checkIn(daysAgo(1, 9)).fatigue(SymptomLevel.MILD).build())
                .checkIn(checkIn(daysAgo(0, 9)).fatigue(SymptomLevel.SEVERE).build())
                .build();

        assertThat(rule.evaluate(ctx))
                .hasValueSatisfying(a -> assertThat(a.details().get("symptoms")).isEqualTo(List.of("fatigue")));
    }

    @Test
    void usesTheLatestCheckInOfEachDay() {
        var ctx = context()
                .checkIn(checkIn(daysAgo(3, 9)).pain(2).build())
                .checkIn(checkIn(daysAgo(2, 9)).pain(1).build())
                .checkIn(checkIn(daysAgo(2, 21)).pain(3).build()) // later the same day: this one counts
                .checkIn(checkIn(daysAgo(1, 9)).pain(4).build())
                .checkIn(checkIn(daysAgo(0, 9)).pain(5).build())
                .build();

        assertThat(rule.evaluate(ctx)).isPresent();
    }

    @Test
    void doesNotTriggerWhenOneDayIsOnlyEqual() {
        var ctx = context()
                .checkIn(checkIn(daysAgo(3, 9)).pain(2).build())
                .checkIn(checkIn(daysAgo(2, 9)).pain(3).build())
                .checkIn(checkIn(daysAgo(1, 9)).pain(3).build())
                .checkIn(checkIn(daysAgo(0, 9)).pain(6).build())
                .build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void doesNotTriggerWhenADayIsMissing() {
        var ctx = context()
                .checkIn(checkIn(daysAgo(4, 9)).pain(2).build())
                .checkIn(checkIn(daysAgo(3, 9)).pain(3).build())
                .checkIn(checkIn(daysAgo(1, 9)).pain(5).build()) // nothing 2 days ago
                .checkIn(checkIn(daysAgo(0, 9)).pain(6).build())
                .build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void doesNotTriggerWithTooFewDays() {
        var ctx = context()
                .checkIn(checkIn(daysAgo(2, 9)).pain(2).build())
                .checkIn(checkIn(daysAgo(1, 9)).pain(4).build())
                .checkIn(checkIn(daysAgo(0, 9)).pain(6).build())
                .build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void doesNotTriggerWhenNotConfigured() {
        var ctx = context().thresholds(defaultsWithout(AlertSettingKey.WORSENING_DAYS))
                .checkIn(checkIn(daysAgo(3, 9)).pain(2).build())
                .checkIn(checkIn(daysAgo(2, 9)).pain(3).build())
                .checkIn(checkIn(daysAgo(1, 9)).pain(5).build())
                .checkIn(checkIn(daysAgo(0, 9)).pain(6).build())
                .build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void groupsByThePatientsLocalDay() {
        // 23:30 and 00:30 Dhaka time are different local days even though they are an hour apart
        var ctx = context()
                .checkIn(checkIn(daysAgo(3, 12)).pain(1).build())
                .checkIn(checkIn(daysAgo(2, 23).plusSeconds(1800)).pain(2).build())
                .checkIn(checkIn(daysAgo(1, 0).plusSeconds(1800)).pain(3).build())
                .checkIn(checkIn(daysAgo(0, 12)).pain(4).build())
                .build();

        assertThat(rule.evaluate(ctx)).isPresent();
    }
}
