package com.yoshin.alert.service.rules;

import static com.yoshin.alert.service.rules.RuleFixtures.NOW;
import static com.yoshin.alert.service.rules.RuleFixtures.checkIn;
import static com.yoshin.alert.service.rules.RuleFixtures.context;
import static com.yoshin.alert.service.rules.RuleFixtures.defaultsWithout;
import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertType;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VitalOutOfRangeRuleTest {

    final VitalOutOfRangeRule rule = new VitalOutOfRangeRule();

    @ParameterizedTest(name = "HR {0}, systolic {1} -> {2} {3}")
    @CsvSource({
            "121, 120, heartRate, ABOVE",
            "49,  120, heartRate, BELOW",
            "80,  161, systolic,  ABOVE",
            "80,  89,  systolic,  BELOW"})
    void triggersWatchOutsideTheRange(int hr, int systolic, String vital, String direction) {
        var c = checkIn(NOW).heartRate(hr).systolic(systolic).build();

        var alert = rule.evaluate(context().checkIn(c).build());

        assertThat(alert).hasValueSatisfying(a -> {
            assertThat(a.type()).isEqualTo(AlertType.VITAL_OUT_OF_RANGE);
            assertThat(a.severity()).isEqualTo(AlertSeverity.WATCH);
            assertThat(violations(a)).singleElement().satisfies(v -> {
                assertThat(v).containsEntry("vital", vital).containsEntry("direction", direction);
            });
        });
    }

    @Test
    void listsEveryViolationInOneAlert() {
        var c = checkIn(NOW).heartRate(130).systolic(170).build();

        assertThat(rule.evaluate(context().checkIn(c).build()))
                .hasValueSatisfying(a -> assertThat(violations(a)).hasSize(2));
    }

    @ParameterizedTest(name = "HR {0}, systolic {1} is within range")
    @CsvSource({"50, 90", "120, 160", "75, 125"})
    void doesNotTriggerInsideTheRangeIncludingLimits(int hr, int systolic) {
        var c = checkIn(NOW).heartRate(hr).systolic(systolic).build();

        assertThat(rule.evaluate(context().checkIn(c).build())).isEmpty();
    }

    @Test
    void doesNotTriggerWhenVitalsWereNotEntered() {
        var c = checkIn(NOW).build();

        assertThat(rule.evaluate(context().checkIn(c).build())).isEmpty();
    }

    @Test
    void doesNotTriggerWhenTheLimitIsNotConfigured() {
        var c = checkIn(NOW).systolic(200).build();
        var ctx = context().thresholds(defaultsWithout(AlertSettingKey.SYSTOLIC_MAX)).checkIn(c).build();

        assertThat(rule.evaluate(ctx)).isEmpty();
    }

    @Test
    void usesThePatientsOverride() {
        var t = RuleFixtures.defaults();
        t.put(AlertSettingKey.SYSTOLIC_MAX, 180);
        var c = checkIn(NOW).systolic(170).build();

        assertThat(rule.evaluate(context().thresholds(t).checkIn(c).build())).isEmpty();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> violations(AlertCandidate a) {
        return (List<Map<String, Object>>) a.details().get("violations");
    }
}
