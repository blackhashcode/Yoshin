package com.yoshin.alert.service.rules;

import com.yoshin.alert.domain.AlertSettingKey;
import com.yoshin.alert.service.AlertThresholds;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.domain.SymptomLevel;
import com.yoshin.patient.domain.Patient;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.test.util.ReflectionTestUtils;

/** In-memory builders for rule unit tests (no Spring, no database). */
final class RuleFixtures {

    static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    /** 2026-12-09 20:00 in Dhaka. */
    static final Instant NOW = LocalDateTime.of(2026, 12, 9, 20, 0).atZone(DHAKA).toInstant();

    private RuleFixtures() {}

    /** The placeholder defaults from the seed (TBD by a clinician). */
    static Map<AlertSettingKey, Integer> defaults() {
        Map<AlertSettingKey, Integer> m = new EnumMap<>(AlertSettingKey.class);
        m.put(AlertSettingKey.MISSED_CHECKIN_HOURS, 36);
        m.put(AlertSettingKey.MISSED_DOSES_IN_ROW, 2);
        m.put(AlertSettingKey.WORSENING_DAYS, 3);
        m.put(AlertSettingKey.SYSTOLIC_MIN, 90);
        m.put(AlertSettingKey.SYSTOLIC_MAX, 160);
        m.put(AlertSettingKey.HEART_RATE_MIN, 50);
        m.put(AlertSettingKey.HEART_RATE_MAX, 120);
        return m;
    }

    static Map<AlertSettingKey, Integer> defaultsWithout(AlertSettingKey... keys) {
        Map<AlertSettingKey, Integer> m = defaults();
        for (AlertSettingKey k : keys) {
            m.remove(k);
        }
        return m;
    }

    static Patient patient(Instant createdAt) {
        Patient p = new Patient(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        p.setTimezone(DHAKA.getId());
        ReflectionTestUtils.setField(p, "createdAt", createdAt);
        return p;
    }

    static CheckIn.Builder checkIn(Instant at) {
        return CheckIn.builder(UUID.randomUUID(), UUID.randomUUID(), at)
                .pain(1).breathlessness(SymptomLevel.NONE).fatigue(SymptomLevel.NONE);
    }

    /** {@code daysAgo} days before today at the given local hour, in Dhaka time. */
    static Instant daysAgo(int daysAgo, int hour) {
        return NOW.atZone(DHAKA).toLocalDate().minusDays(daysAgo).atTime(hour, 0).atZone(DHAKA).toInstant();
    }

    static Context context() {
        return new Context();
    }

    static final class Context {
        private Map<AlertSettingKey, Integer> thresholds = defaults();
        private Patient patient = RuleFixtures.patient(NOW.minusSeconds(90L * 24 * 3600));
        private Instant now = NOW;
        private CheckIn triggering;
        private final List<CheckIn> recent = new ArrayList<>();
        private Instant lastCheckInAt;
        private final List<DoseSlot> doses = new ArrayList<>();

        Context thresholds(Map<AlertSettingKey, Integer> t) { this.thresholds = t; return this; }
        Context patient(Patient p) { this.patient = p; return this; }
        Context now(Instant n) { this.now = n; return this; }
        Context lastCheckInAt(Instant at) { this.lastCheckInAt = at; return this; }

        /** Adds to the history; the last one added is the triggering check-in. */
        Context checkIn(CheckIn c) {
            recent.add(c);
            triggering = c;
            lastCheckInAt = c.getCheckedInAt();
            return this;
        }

        /** Add doses most recent first. */
        Context dose(Instant at, Boolean taken) {
            doses.add(new DoseSlot(UUID.randomUUID(), at, taken));
            return this;
        }

        RuleContext build() {
            return new RuleContext(patient, AlertThresholds.of(thresholds), now, triggering, List.copyOf(recent),
                    lastCheckInAt, List.copyOf(doses));
        }
    }
}
