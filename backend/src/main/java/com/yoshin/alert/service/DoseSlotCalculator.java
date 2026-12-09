package com.yoshin.alert.service;

import com.yoshin.alert.service.rules.DoseSlot;
import com.yoshin.patient.domain.MedicationLog;
import com.yoshin.patient.domain.MedicationSchedule;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Expands medication schedules into the doses that were due in a window and matches them with dose logs.
 * Schedule times are local times in the patient's timezone.
 */
public final class DoseSlotCalculator {

    private DoseSlotCalculator() {}

    private record Key(UUID scheduleId, Instant at) {}

    /**
     * @param from  start of the window (doses before it are ignored)
     * @param now   end of the window
     * @param grace a due dose with no log only counts as missed once this much time has passed
     * @return due doses, most recent first
     */
    public static List<DoseSlot> dueDoses(ZoneId zone, Instant from, Instant now, Duration grace,
                                          Collection<MedicationSchedule> schedules, Collection<MedicationLog> logs) {
        Map<Key, MedicationLog> logByKey = new HashMap<>();
        for (MedicationLog log : logs) {
            logByKey.put(new Key(log.getMedicationScheduleId(), log.getScheduledFor()), log);
        }

        List<DoseSlot> due = new ArrayList<>();
        Set<Key> seen = new HashSet<>();
        Instant missedCutoff = now.minus(grace);
        for (MedicationSchedule s : schedules) {
            Instant start = s.getCreatedAt() != null && s.getCreatedAt().isAfter(from) ? s.getCreatedAt() : from;
            for (LocalDate day = start.atZone(zone).toLocalDate(); !day.isAfter(now.atZone(zone).toLocalDate());
                 day = day.plusDays(1)) {
                if (!s.appliesOn(day.getDayOfWeek())) {
                    continue;
                }
                Instant at = day.atTime(s.getTimeOfDay()).atZone(zone).toInstant();
                if (at.isBefore(start) || at.isAfter(now)) {
                    continue;
                }
                Key key = new Key(s.getId(), at);
                seen.add(key);
                MedicationLog log = logByKey.get(key);
                if (log != null) {
                    due.add(new DoseSlot(s.getId(), at, log.isTaken()));
                } else if (!at.isAfter(missedCutoff)) {
                    due.add(new DoseSlot(s.getId(), at, null));
                }
                // else: still within the grace period, not counted yet
            }
        }
        // logs that do not match a current schedule slot (e.g. the time was changed later) still count
        for (Map.Entry<Key, MedicationLog> e : logByKey.entrySet()) {
            Instant at = e.getKey().at();
            if (!seen.contains(e.getKey()) && !at.isBefore(from) && !at.isAfter(now)) {
                due.add(new DoseSlot(e.getKey().scheduleId(), at, e.getValue().isTaken()));
            }
        }
        due.sort(Comparator.comparing(DoseSlot::scheduledFor).reversed());
        return due;
    }
}
