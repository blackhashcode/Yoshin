package com.yoshin.patient.domain;

import com.yoshin.common.persistence.SyncedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/** A dose time in the patient's local timezone ({@link Patient#getTimezone()}). */
@Entity
@Table(name = "medication_schedule")
public class MedicationSchedule extends SyncedEntity {

    @Column(name = "medication_id", nullable = false)
    private UUID medicationId;

    @Column(name = "time_of_day", nullable = false)
    private LocalTime timeOfDay;

    @Convert(converter = DaysOfWeekConverter.class)
    @Column(name = "days_of_week", nullable = false)
    private Set<DayOfWeek> daysOfWeek = EnumSet.allOf(DayOfWeek.class);

    protected MedicationSchedule() {}

    public MedicationSchedule(UUID medicationId, LocalTime timeOfDay, Set<DayOfWeek> daysOfWeek) {
        this.medicationId = medicationId;
        this.timeOfDay = timeOfDay;
        setDaysOfWeek(daysOfWeek);
    }

    public boolean appliesOn(DayOfWeek day) {
        return daysOfWeek.contains(day);
    }

    public UUID getMedicationId() { return medicationId; }
    public LocalTime getTimeOfDay() { return timeOfDay; }

    public Set<DayOfWeek> getDaysOfWeek() {
        return EnumSet.copyOf(daysOfWeek);
    }

    public void setTimeOfDay(LocalTime timeOfDay) { this.timeOfDay = timeOfDay; }

    public void setDaysOfWeek(Set<DayOfWeek> daysOfWeek) {
        if (daysOfWeek == null || daysOfWeek.isEmpty()) {
            throw new IllegalArgumentException("A schedule needs at least one day");
        }
        this.daysOfWeek = EnumSet.copyOf(daysOfWeek);
    }
}
