package com.yoshin.alert.service;

import com.yoshin.alert.api.AlertDtos.InboxAlertResponse;
import com.yoshin.alert.domain.Alert;
import com.yoshin.alert.domain.AlertRecipient;
import com.yoshin.alert.repository.AlertRecipientRepository;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.error.NotFoundException;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.patient.service.PatientAccessPolicy;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** FR-9 in-app delivery: the alert inbox of a PATIENT or FAMILY user (polled by the app / sync). */
@Service
public class PatientAlertService {

    private final AlertRepository alerts;
    private final AlertRecipientRepository recipients;
    private final PatientAccessPolicy access;
    private final AlertMapper mapper;
    private final Clock clock;

    public PatientAlertService(AlertRepository alerts, AlertRecipientRepository recipients, PatientAccessPolicy access,
                               AlertMapper mapper, Clock clock) {
        this.alerts = alerts;
        this.recipients = recipients;
        this.access = access;
        this.mapper = mapper;
        this.clock = clock;
    }

    /** Alerts addressed to this user, for patients they may currently see. Marks them delivered. */
    @Transactional
    public PageResponse<InboxAlertResponse> inbox(CurrentUser user, Pageable pageable) {
        List<UUID> patientIds = access.alertPatientIds(user);
        if (patientIds.isEmpty()) {
            return new PageResponse<>(List.of(), pageable.getPageNumber(), pageable.getPageSize(), 0, 0);
        }
        Page<Object[]> page = alerts.findInbox(user.userId(), patientIds, pageable);
        PageResponse<InboxAlertResponse> result = PageResponse.of(page,
                row -> new InboxAlertResponse(mapper.toResponse((Alert) row[0]), (Instant) row[1]));
        if (!result.content().isEmpty()) {
            recipients.markDelivered(user.userId(), result.content().stream().map(r -> r.alert().id()).toList(),
                    clock.instant());
        }
        return result;
    }

    /** 404 unless the alert was addressed to this user and they may still see its patient. */
    @Transactional
    public void markRead(CurrentUser user, UUID alertId) {
        AlertRecipient recipient = recipients.findByAlertIdAndUserId(alertId, user.userId())
                .orElseThrow(() -> new NotFoundException("Alert", alertId));
        Alert alert = alerts.findById(alertId).filter(a -> a.getDeletedAt() == null)
                .orElseThrow(() -> new NotFoundException("Alert", alertId));
        if (!access.alertPatientIds(user).contains(alert.getPatientId())) {
            throw new NotFoundException("Alert", alertId);
        }
        recipient.markRead(clock.instant());
    }
}
