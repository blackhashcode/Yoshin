package com.yoshin.alert.domain;

import com.yoshin.common.persistence.SyncedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "alert")
public class Alert extends SyncedEntity {

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertSeverity severity;

    /** i18n key; clients render the text in the user's language. */
    @Column(name = "message_key", nullable = false)
    private String messageKey;

    /** JSON object with rule-specific facts, e.g. {@code {"systolic":172,"limit":160}}. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String details = "{}";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertStatus status = AlertStatus.OPEN;

    @Column(name = "acknowledged_by")
    private UUID acknowledgedBy;

    @Column(name = "acknowledged_at")
    private Instant acknowledgedAt;

    @Column(name = "resolved_by")
    private UUID resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "resolution_note", length = 1000)
    private String resolutionNote;

    @Column(name = "source_check_in_id")
    private UUID sourceCheckInId;

    protected Alert() {}

    public Alert(UUID patientId, AlertType type, AlertSeverity severity, String messageKey,
                 String detailsJson, UUID sourceCheckInId) {
        this.patientId = patientId;
        this.type = type;
        this.severity = severity;
        this.messageKey = messageKey;
        this.details = detailsJson == null ? "{}" : detailsJson;
        this.sourceCheckInId = sourceCheckInId;
    }

    public boolean isOpen() {
        return status == AlertStatus.OPEN;
    }

    public void acknowledge(UUID clinicianId, Instant now, String note) {
        if (status != AlertStatus.OPEN) {
            throw new IllegalStateException("Only OPEN alerts can be acknowledged (was " + status + ")");
        }
        status = AlertStatus.ACKNOWLEDGED;
        acknowledgedBy = clinicianId;
        acknowledgedAt = now;
        if (note != null) {
            resolutionNote = note;
        }
    }

    public void resolve(UUID clinicianId, Instant now, String note) {
        if (status == AlertStatus.RESOLVED) {
            throw new IllegalStateException("Alert is already resolved");
        }
        if (acknowledgedAt == null) {
            acknowledgedBy = clinicianId;
            acknowledgedAt = now;
        }
        status = AlertStatus.RESOLVED;
        resolvedBy = clinicianId;
        resolvedAt = now;
        if (note != null) {
            resolutionNote = note;
        }
    }

    public UUID getPatientId() { return patientId; }
    public AlertType getType() { return type; }
    public AlertSeverity getSeverity() { return severity; }
    public String getMessageKey() { return messageKey; }
    public String getDetails() { return details; }
    public AlertStatus getStatus() { return status; }
    public UUID getAcknowledgedBy() { return acknowledgedBy; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public UUID getResolvedBy() { return resolvedBy; }
    public Instant getResolvedAt() { return resolvedAt; }
    public String getResolutionNote() { return resolutionNote; }
    public UUID getSourceCheckInId() { return sourceCheckInId; }
}
