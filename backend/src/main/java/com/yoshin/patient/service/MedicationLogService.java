package com.yoshin.patient.service;

import com.yoshin.alert.service.AlertEngine;
import com.yoshin.alert.service.rules.RuleTrigger;
import com.yoshin.common.error.ConflictException;
import com.yoshin.common.error.NotFoundException;
import com.yoshin.common.web.ClientTimestamps;
import com.yoshin.common.web.Upsert;
import com.yoshin.patient.api.MedicationLogDtos.CreateMedicationLogRequest;
import com.yoshin.patient.api.MedicationLogDtos.MedicationLogResponse;
import com.yoshin.patient.api.MedicationLogDtos.MedicationLogResult;
import com.yoshin.patient.domain.MedicationLog;
import com.yoshin.patient.domain.MedicationSchedule;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.repository.MedicationLogRepository;
import com.yoshin.patient.repository.MedicationRepository;
import com.yoshin.patient.repository.MedicationScheduleRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MedicationLogService {

    private final MedicationLogRepository logs;
    private final MedicationScheduleRepository schedules;
    private final MedicationRepository medications;
    private final PatientLookup patients;
    private final AlertEngine engine;
    private final ClientTimestamps timestamps;

    public MedicationLogService(MedicationLogRepository logs, MedicationScheduleRepository schedules,
                                MedicationRepository medications, PatientLookup patients, AlertEngine engine,
                                ClientTimestamps timestamps) {
        this.logs = logs;
        this.schedules = schedules;
        this.medications = medications;
        this.patients = patients;
        this.engine = engine;
        this.timestamps = timestamps;
    }

    /**
     * Idempotent on the client id and on the dose slot (schedule + scheduled time): a dose is logged once,
     * the first answer wins. A missed dose may raise a missed-medication alert.
     */
    @Transactional
    public Upsert<MedicationLogResult> log(UUID patientId, CreateMedicationLogRequest req) {
        Patient patient = patients.require(patientId);
        Optional<MedicationLog> existing = logs.findById(req.id())
                .or(() -> logs.findByMedicationScheduleIdAndScheduledFor(req.medicationScheduleId(), req.scheduledFor()));
        if (existing.isPresent()) {
            MedicationLog log = existing.get();
            if (!log.getPatientId().equals(patientId)) {
                throw new ConflictException("A record with id " + req.id() + " already exists");
            }
            return new Upsert<>(new MedicationLogResult(toResponse(log), patient.getRiskLevel()), false);
        }
        requireOwnSchedule(patientId, req.medicationScheduleId());
        timestamps.requireNotInFuture("loggedAt", req.loggedAt());

        MedicationLog log = logs.save(new MedicationLog(req.id(), patientId, req.medicationScheduleId(),
                req.scheduledFor(), req.taken(), req.loggedAt()));
        logs.flush();
        var result = engine.evaluate(patient, RuleTrigger.MEDICATION_LOG, null);
        return new Upsert<>(new MedicationLogResult(toResponse(log), result.riskLevel()), true);
    }

    /** 404 (not 403) for someone else's schedule, so schedule ids cannot be probed. */
    private void requireOwnSchedule(UUID patientId, UUID scheduleId) {
        boolean own = schedules.findById(scheduleId)
                .filter(s -> s.getDeletedAt() == null)
                .map(MedicationSchedule::getMedicationId)
                .flatMap(medications::findById)
                .filter(m -> m.getPatientId().equals(patientId))
                .isPresent();
        if (!own) {
            throw new NotFoundException("Medication schedule", scheduleId);
        }
    }

    static MedicationLogResponse toResponse(MedicationLog l) {
        return new MedicationLogResponse(l.getId(), l.getMedicationScheduleId(), l.getScheduledFor(), l.isTaken(),
                l.getLoggedAt());
    }
}
