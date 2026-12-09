package com.yoshin.alert.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.alert.service.rules.DoseSlot;
import com.yoshin.patient.domain.MedicationLog;
import com.yoshin.patient.domain.MedicationSchedule;
import java.time.DayOfWeek;
import java.time.Duration;
import java.util.EnumSet;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class DoseSlotCalculatorTest {

    static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    static final Duration GRACE = Duration.ofHours(2);

    static Instant dhaka(int day, int hour) {
        return LocalDateTime.of(2026, 12, day, hour, 0).atZone(DHAKA).toInstant();
    }

    static MedicationSchedule schedule(LocalTime time, EnumSet<DayOfWeek> days, Instant createdAt) {
        MedicationSchedule s = new MedicationSchedule(UUID.randomUUID(), time, days);
        ReflectionTestUtils.setField(s, "createdAt", createdAt);
        return s;
    }

    static MedicationLog log(MedicationSchedule s, Instant at, boolean taken) {
        return new MedicationLog(UUID.randomUUID(), UUID.randomUUID(), s.getId(), at, taken, at);
    }

    @Test
    void expandsDailyDosesInThePatientsTimezoneMostRecentFirst() {
        var s = schedule(LocalTime.of(8, 0), EnumSet.allOf(DayOfWeek.class), dhaka(1, 0));

        List<DoseSlot> doses = DoseSlotCalculator.dueDoses(DHAKA, dhaka(7, 0), dhaka(9, 12), GRACE, List.of(s), List.of());

        assertThat(doses).extracting(DoseSlot::scheduledFor).containsExactly(dhaka(9, 8), dhaka(8, 8), dhaka(7, 8));
        assertThat(doses).allMatch(DoseSlot::missed);
    }

    @Test
    void anUnloggedDoseInsideTheGracePeriodIsNotCountedYet() {
        var s = schedule(LocalTime.of(8, 0), EnumSet.allOf(DayOfWeek.class), dhaka(1, 0));

        List<DoseSlot> doses = DoseSlotCalculator.dueDoses(DHAKA, dhaka(8, 0), dhaka(9, 9), GRACE, List.of(s), List.of());

        assertThat(doses).extracting(DoseSlot::scheduledFor).containsExactly(dhaka(8, 8));
    }

    @Test
    void aLoggedDoseCountsEvenInsideTheGracePeriod() {
        var s = schedule(LocalTime.of(8, 0), EnumSet.allOf(DayOfWeek.class), dhaka(1, 0));

        List<DoseSlot> doses = DoseSlotCalculator.dueDoses(DHAKA, dhaka(9, 0), dhaka(9, 9), GRACE, List.of(s),
                List.of(log(s, dhaka(9, 8), true)));

        assertThat(doses).singleElement().satisfies(d -> assertThat(d.taken()).isTrue());
    }

    @Test
    void skipsDaysTheScheduleDoesNotApplyToAndDosesBeforeItExisted() {
        // 2026-12-07 is a Monday
        var mondays = schedule(LocalTime.of(8, 0), EnumSet.of(DayOfWeek.MONDAY), dhaka(1, 0));
        var newOne = schedule(LocalTime.of(20, 0), EnumSet.allOf(DayOfWeek.class), dhaka(8, 12));

        List<DoseSlot> doses = DoseSlotCalculator.dueDoses(DHAKA, dhaka(5, 0), dhaka(9, 23), GRACE,
                List.of(mondays, newOne), List.of());

        assertThat(doses).extracting(DoseSlot::scheduledFor).containsExactly(dhaka(9, 20), dhaka(8, 20), dhaka(7, 8));
    }

    @Test
    void keepsLogsWhoseSlotNoLongerMatchesTheSchedule() {
        var s = schedule(LocalTime.of(9, 0), EnumSet.allOf(DayOfWeek.class), dhaka(1, 0)); // was 08:00 before

        List<DoseSlot> doses = DoseSlotCalculator.dueDoses(DHAKA, dhaka(9, 0), dhaka(9, 9), GRACE, List.of(s),
                List.of(log(s, dhaka(9, 8), false)));

        assertThat(doses).extracting(DoseSlot::scheduledFor).containsExactly(dhaka(9, 8));
    }
}
