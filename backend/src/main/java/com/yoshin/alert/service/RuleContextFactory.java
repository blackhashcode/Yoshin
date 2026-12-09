package com.yoshin.alert.service;

import com.yoshin.alert.service.rules.DoseSlot;
import com.yoshin.alert.service.rules.RuleContext;
import com.yoshin.alert.service.rules.RuleTrigger;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.patient.domain.Medication;
import com.yoshin.patient.domain.MedicationSchedule;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.repository.MedicationLogRepository;
import com.yoshin.patient.repository.MedicationRepository;
import com.yoshin.patient.repository.MedicationScheduleRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Loads the data the rules need for one patient, once per evaluation. */
@Component
class RuleContextFactory {

    static final Duration CHECK_IN_LOOKBACK = Duration.ofDays(30);
    static final Duration DOSE_LOOKBACK = Duration.ofDays(7);

    private final AlertSettingsService settings;
    private final CheckInRepository checkIns;
    private final MedicationRepository medications;
    private final MedicationScheduleRepository schedules;
    private final MedicationLogRepository medicationLogs;
    private final Duration doseGrace;

    RuleContextFactory(AlertSettingsService settings, CheckInRepository checkIns, MedicationRepository medications,
                       MedicationScheduleRepository schedules, MedicationLogRepository medicationLogs,
                       @Value("${yoshin.alerts.dose-grace:PT2H}") Duration doseGrace) {
        this.settings = settings;
        this.checkIns = checkIns;
        this.medications = medications;
        this.schedules = schedules;
        this.medicationLogs = medicationLogs;
        this.doseGrace = doseGrace;
    }

    RuleContext build(Patient patient, RuleTrigger trigger, CheckIn triggeringCheckIn, Instant now) {
        // an offline check-in may be older than "now": look back from whichever is earlier
        Instant anchor = triggeringCheckIn != null && triggeringCheckIn.getCheckedInAt().isBefore(now)
                ? triggeringCheckIn.getCheckedInAt() : now;
        List<CheckIn> recent = trigger == RuleTrigger.CHECK_IN
                ? checkIns.findByPatientIdAndCheckedInAtAfterAndDeletedAtIsNullOrderByCheckedInAtAsc(
                        patient.getId(), anchor.minus(CHECK_IN_LOOKBACK))
                : List.of();
        Instant lastCheckInAt = checkIns.findFirstByPatientIdAndDeletedAtIsNullOrderByCheckedInAtDesc(patient.getId())
                .map(CheckIn::getCheckedInAt).orElse(null);
        List<DoseSlot> doses = trigger == RuleTrigger.CHECK_IN ? List.of() : dueDoses(patient, now);
        return new RuleContext(patient, settings.effectiveFor(patient), now, triggeringCheckIn, recent,
                lastCheckInAt, doses);
    }

    private List<DoseSlot> dueDoses(Patient patient, Instant now) {
        List<java.util.UUID> medicationIds = medications.findByPatientIdAndActiveIsTrueAndDeletedAtIsNull(patient.getId())
                .stream().map(Medication::getId).toList();
        if (medicationIds.isEmpty()) {
            return List.of();
        }
        List<MedicationSchedule> active = schedules.findByMedicationIdInAndDeletedAtIsNull(medicationIds);
        Instant from = now.minus(DOSE_LOOKBACK);
        var logs = medicationLogs.findByPatientIdAndScheduledForBetweenAndDeletedAtIsNull(patient.getId(), from, now);
        return DoseSlotCalculator.dueDoses(patient.zoneId(), from, now, doseGrace, active, logs);
    }
}
