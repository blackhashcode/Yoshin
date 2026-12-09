package com.yoshin.checkin.service;

import com.yoshin.alert.service.AlertEngine;
import com.yoshin.alert.service.AlertMapper;
import com.yoshin.alert.service.rules.RuleTrigger;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.checkin.api.CheckInDtos.CheckInResponse;
import com.yoshin.checkin.api.CheckInDtos.CheckInResult;
import com.yoshin.checkin.api.CheckInDtos.CreateCheckInRequest;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.domain.CheckInSource;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.common.error.ConflictException;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.common.web.ClientTimestamps;
import com.yoshin.common.web.Upsert;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.service.PatientLookup;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckInService {

    private final CheckInRepository checkIns;
    private final AlertRepository alerts;
    private final PatientLookup patients;
    private final AlertEngine engine;
    private final AlertMapper alertMapper;
    private final ClientTimestamps timestamps;

    public CheckInService(CheckInRepository checkIns, AlertRepository alerts, PatientLookup patients,
                          AlertEngine engine, AlertMapper alertMapper, ClientTimestamps timestamps) {
        this.checkIns = checkIns;
        this.alerts = alerts;
        this.patients = patients;
        this.engine = engine;
        this.alertMapper = alertMapper;
        this.timestamps = timestamps;
    }

    /**
     * Stores a check-in from the patient app and runs the check-in rules. Idempotent on the client id:
     * resending returns the stored check-in and the alerts it raised, without evaluating rules again.
     */
    @Transactional
    public Upsert<CheckInResult> submit(UUID patientId, CreateCheckInRequest req) {
        Patient patient = patients.require(patientId);
        var existing = checkIns.findById(req.id());
        if (existing.isPresent()) {
            CheckIn c = existing.get();
            if (!c.getPatientId().equals(patientId)) {
                throw new ConflictException("A record with id " + req.id() + " already exists");
            }
            var raised = alerts.findBySourceCheckInIdAndDeletedAtIsNull(c.getId()).stream()
                    .map(alertMapper::toResponse).toList();
            return new Upsert<>(new CheckInResult(toResponse(c), raised, patient.getRiskLevel()), false);
        }
        timestamps.requireNotInFuture("checkedInAt", req.checkedInAt());

        CheckIn checkIn = checkIns.save(CheckIn.builder(req.id(), patientId, req.checkedInAt())
                .pain(req.pain())
                .breathlessness(req.breathlessness())
                .fatigue(req.fatigue())
                .heartRate(req.heartRate())
                .systolic(req.systolic())
                .diastolic(req.diastolic())
                .chestPain(req.chestPain())
                .notes(req.notes())
                .source(CheckInSource.APP)
                .build());
        checkIns.flush(); // surface a concurrent duplicate id here, before alerts are raised

        AlertEngine.Result result = engine.evaluate(patient, RuleTrigger.CHECK_IN, checkIn);
        return new Upsert<>(new CheckInResult(toResponse(checkIn),
                result.raised().stream().map(alertMapper::toResponse).toList(), result.riskLevel()), true);
    }

    @Transactional(readOnly = true)
    public PageResponse<CheckInResponse> history(UUID patientId, Pageable pageable) {
        Page<CheckIn> page = checkIns.findByPatientIdAndDeletedAtIsNull(patientId, pageable);
        return PageResponse.of(page, CheckInService::toResponse);
    }

    public static CheckInResponse toResponse(CheckIn c) {
        return new CheckInResponse(c.getId(), c.getPatientId(), c.getCheckedInAt(), c.getPain(), c.getBreathlessness(),
                c.getFatigue(), toInt(c.getHeartRate()), toInt(c.getSystolic()), toInt(c.getDiastolic()),
                c.isChestPain(), c.isEmergencyFlag(), c.getNotes(), c.getSource(), c.getCreatedAt());
    }

    private static Integer toInt(Short s) {
        return s == null ? null : s.intValue();
    }
}
