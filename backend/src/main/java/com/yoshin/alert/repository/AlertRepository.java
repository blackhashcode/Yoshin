package com.yoshin.alert.repository;

import com.yoshin.alert.domain.Alert;
import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.domain.AlertType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertRepository extends JpaRepository<Alert, UUID> {

    List<Alert> findByPatientIdAndStatusAndDeletedAtIsNull(UUID patientId, AlertStatus status);

    boolean existsByPatientIdAndTypeAndStatusInAndDeletedAtIsNull(
            UUID patientId, AlertType type, Collection<AlertStatus> statuses);

    List<Alert> findBySourceCheckInIdAndDeletedAtIsNull(UUID checkInId);

    /** A user's alert inbox: alerts addressed to them for the given patients, with their read time. */
    @Query(value = """
            select a, r.readAt from Alert a
            join AlertRecipient r on r.alertId = a.id
            where r.userId = :userId and a.patientId in :patientIds and a.deletedAt is null
            """,
            countQuery = """
            select count(a) from Alert a
            join AlertRecipient r on r.alertId = a.id
            where r.userId = :userId and a.patientId in :patientIds and a.deletedAt is null
            """)
    Page<Object[]> findInbox(@Param("userId") UUID userId, @Param("patientIds") Collection<UUID> patientIds,
                             Pageable pageable);

    Page<Alert> findByPatientIdAndDeletedAtIsNull(UUID patientId, Pageable pageable);

    /** Alerts across a clinician's assigned patients, optionally filtered. Null filters match everything. */
    @Query("""
            select a from Alert a
            join Patient p on p.id = a.patientId
            where p.assignedClinicianId = :clinicianId
              and a.deletedAt is null
              and (:status is null or a.status = :status)
              and (:severity is null or a.severity = :severity)
              and (:patientId is null or a.patientId = :patientId)
            """)
    Page<Alert> findForClinician(@Param("clinicianId") UUID clinicianId,
                                 @Param("status") AlertStatus status,
                                 @Param("severity") AlertSeverity severity,
                                 @Param("patientId") UUID patientId,
                                 Pageable pageable);

    /** Highest open severity per patient, for risk-level derivation in bulk. */
    @Query("""
            select a.patientId, a.severity from Alert a
            where a.patientId in :patientIds and a.status = com.yoshin.alert.domain.AlertStatus.OPEN
              and a.deletedAt is null
            """)
    List<Object[]> findOpenSeverities(@Param("patientIds") Collection<UUID> patientIds);

    List<Alert> findByPatientIdAndUpdatedAtAfter(UUID patientId, Instant since);

    /**
     * For /sync/pull: alerts addressed to this user whose alert or read state changed after {@code since}
     * (soft-deleted ones included), with the user's read time.
     */
    @Query("""
            select a, r.readAt from Alert a
            join AlertRecipient r on r.alertId = a.id
            where r.userId = :userId and a.patientId in :patientIds
              and (a.updatedAt > :since or r.updatedAt > :since)
            order by a.createdAt
            """)
    List<Object[]> findChangedForRecipient(@Param("userId") UUID userId,
                                           @Param("patientIds") Collection<UUID> patientIds,
                                           @Param("since") Instant since);
}
