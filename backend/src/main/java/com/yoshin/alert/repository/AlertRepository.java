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

    boolean existsByPatientIdAndTypeAndStatusAndDeletedAtIsNull(UUID patientId, AlertType type, AlertStatus status);

    Page<Alert> findByPatientIdAndDeletedAtIsNull(UUID patientId, Pageable pageable);

    /** Alerts across a clinician's assigned patients, optionally filtered. Null filters match everything. */
    @Query("""
            select a from Alert a
            join Patient p on p.id = a.patientId
            where p.assignedClinicianId = :clinicianId
              and a.deletedAt is null
              and (:status is null or a.status = :status)
              and (:severity is null or a.severity = :severity)
            """)
    Page<Alert> findForClinician(@Param("clinicianId") UUID clinicianId,
                                 @Param("status") AlertStatus status,
                                 @Param("severity") AlertSeverity severity,
                                 Pageable pageable);

    /** Highest open severity per patient, for risk-level derivation in bulk. */
    @Query("""
            select a.patientId, a.severity from Alert a
            where a.patientId in :patientIds and a.status = com.yoshin.alert.domain.AlertStatus.OPEN
              and a.deletedAt is null
            """)
    List<Object[]> findOpenSeverities(@Param("patientIds") Collection<UUID> patientIds);

    List<Alert> findByPatientIdAndUpdatedAtAfter(UUID patientId, Instant since);
}
