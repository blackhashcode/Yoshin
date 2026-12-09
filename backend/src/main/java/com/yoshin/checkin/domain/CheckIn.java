package com.yoshin.checkin.domain;

import com.yoshin.common.persistence.SyncedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Daily check-in. Append-only: there are no setters; a stored check-in is never changed.
 * The ID comes from the device so offline submissions are idempotent.
 */
@Entity
@Table(name = "check_in")
public class CheckIn extends SyncedEntity {

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "checked_in_at", nullable = false)
    private Instant checkedInAt;

    @Column(nullable = false)
    private short pain;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SymptomLevel breathlessness;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SymptomLevel fatigue;

    @Column(name = "heart_rate")
    private Short heartRate;

    private Short systolic;

    private Short diastolic;

    @Column(name = "chest_pain", nullable = false)
    private boolean chestPain;

    @Column(name = "emergency_flag", nullable = false)
    private boolean emergencyFlag;

    @Column(length = 1000)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CheckInSource source = CheckInSource.APP;

    protected CheckIn() {}

    private CheckIn(Builder b) {
        super(b.id);
        this.patientId = b.patientId;
        this.checkedInAt = b.checkedInAt;
        this.pain = (short) b.pain;
        this.breathlessness = b.breathlessness;
        this.fatigue = b.fatigue;
        this.heartRate = b.heartRate;
        this.systolic = b.systolic;
        this.diastolic = b.diastolic;
        this.chestPain = b.chestPain;
        this.notes = b.notes;
        this.source = b.source;
        // Decided rule (docs/data-model.md): emergency = chest pain OR severe breathlessness.
        this.emergencyFlag = b.chestPain || b.breathlessness == SymptomLevel.SEVERE;
    }

    public static Builder builder(UUID id, UUID patientId, Instant checkedInAt) {
        return new Builder(id, patientId, checkedInAt);
    }

    public UUID getPatientId() { return patientId; }
    public Instant getCheckedInAt() { return checkedInAt; }
    public int getPain() { return pain; }
    public SymptomLevel getBreathlessness() { return breathlessness; }
    public SymptomLevel getFatigue() { return fatigue; }
    public Short getHeartRate() { return heartRate; }
    public Short getSystolic() { return systolic; }
    public Short getDiastolic() { return diastolic; }
    public boolean isChestPain() { return chestPain; }
    public boolean isEmergencyFlag() { return emergencyFlag; }
    public String getNotes() { return notes; }
    public CheckInSource getSource() { return source; }

    public static final class Builder {
        private final UUID id;
        private final UUID patientId;
        private final Instant checkedInAt;
        private int pain;
        private SymptomLevel breathlessness = SymptomLevel.NONE;
        private SymptomLevel fatigue = SymptomLevel.NONE;
        private Short heartRate;
        private Short systolic;
        private Short diastolic;
        private boolean chestPain;
        private String notes;
        private CheckInSource source = CheckInSource.APP;

        private Builder(UUID id, UUID patientId, Instant checkedInAt) {
            this.id = id;
            this.patientId = patientId;
            this.checkedInAt = checkedInAt;
        }

        public Builder pain(int pain) {
            if (pain < 0 || pain > 10) {
                throw new IllegalArgumentException("pain must be 0-10");
            }
            this.pain = pain;
            return this;
        }

        public Builder breathlessness(SymptomLevel v) { this.breathlessness = v; return this; }
        public Builder fatigue(SymptomLevel v) { this.fatigue = v; return this; }
        public Builder heartRate(Integer v) { this.heartRate = v == null ? null : v.shortValue(); return this; }
        public Builder systolic(Integer v) { this.systolic = v == null ? null : v.shortValue(); return this; }
        public Builder diastolic(Integer v) { this.diastolic = v == null ? null : v.shortValue(); return this; }
        public Builder chestPain(boolean v) { this.chestPain = v; return this; }
        public Builder notes(String v) { this.notes = v; return this; }
        public Builder source(CheckInSource v) { this.source = v; return this; }

        public CheckIn build() {
            return new CheckIn(this);
        }
    }
}
