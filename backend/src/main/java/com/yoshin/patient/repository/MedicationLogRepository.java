package com.yoshin.patient.repository;

import com.yoshin.patient.domain.MedicationLog;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicationLogRepository extends JpaRepository<MedicationLog, UUID> {

    Optional<MedicationLog> findByMedicationScheduleIdAndScheduledFor(UUID scheduleId, Instant scheduledFor);

    /** Most recent doses first; used by the missed-medication rule. */
    List<MedicationLog> findByPatientIdAndDeletedAtIsNullOrderByScheduledForDesc(UUID patientId, Pageable pageable);

    List<MedicationLog> findByPatientIdAndScheduledForBetweenAndDeletedAtIsNull(
            UUID patientId, Instant from, Instant to);

    List<MedicationLog> findByPatientIdAndUpdatedAtAfter(UUID patientId, Instant since);
}
