package com.yoshin.alert.service;

import com.yoshin.alert.api.ClinicianAlertDtos.AlertAction;
import com.yoshin.alert.api.ClinicianAlertDtos.ClinicianAlertResponse;
import com.yoshin.alert.api.ClinicianAlertDtos.UpdateAlertRequest;
import com.yoshin.alert.domain.Alert;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.error.ConflictException;
import com.yoshin.common.error.NotFoundException;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.service.PatientAccessPolicy;
import com.yoshin.patient.service.PatientNames;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** FR-15: alerts across the clinician's assigned patients; acknowledge and resolve. */
@Service
public class ClinicianAlertService {

    private final AlertRepository alerts;
    private final AlertMapper mapper;
    private final PatientAccessPolicy access;
    private final PatientNames names;
    private final RiskLevelService riskLevels;
    private final Clock clock;

    public ClinicianAlertService(AlertRepository alerts, AlertMapper mapper, PatientAccessPolicy access,
                                 PatientNames names, RiskLevelService riskLevels, Clock clock) {
        this.alerts = alerts;
        this.mapper = mapper;
        this.access = access;
        this.names = names;
        this.riskLevels = riskLevels;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<ClinicianAlertResponse> list(CurrentUser user, AlertStatus status, AlertSeverity severity,
                                                     UUID patientId, Pageable pageable) {
        if (patientId != null) {
            access.requireClinicalAccess(user, patientId);
        }
        Page<Alert> page = alerts.findForClinician(user.clinicianId(), status, severity, patientId, pageable);
        Map<UUID, String> byPatient = names.of(page.getContent().stream().map(Alert::getPatientId).toList());
        return PageResponse.of(page, a -> new ClinicianAlertResponse(mapper.toResponse(a), byPatient.get(a.getPatientId())));
    }

    /** 404 for an unknown alert, 403 for another clinician's patient, 409 for a transition that is not allowed. */
    @Transactional
    public ClinicianAlertResponse update(CurrentUser user, UUID alertId, UpdateAlertRequest req) {
        Alert alert = alerts.findById(alertId).filter(a -> a.getDeletedAt() == null)
                .orElseThrow(() -> new NotFoundException("Alert", alertId));
        Patient patient = access.requireClinicalAccess(user, alert.getPatientId());
        String note = req.note() == null || req.note().isBlank() ? null : req.note().trim();
        try {
            if (req.status() == AlertAction.ACKNOWLEDGED) {
                alert.acknowledge(user.clinicianId(), clock.instant(), note);
            } else {
                alert.resolve(user.clinicianId(), clock.instant(), note);
            }
        } catch (IllegalStateException e) {
            throw new ConflictException(e.getMessage());
        }
        alerts.flush();
        riskLevels.recalculate(patient);
        return new ClinicianAlertResponse(mapper.toResponse(alert), names.of(java.util.List.of(patient.getId()))
                .get(patient.getId()));
    }
}
