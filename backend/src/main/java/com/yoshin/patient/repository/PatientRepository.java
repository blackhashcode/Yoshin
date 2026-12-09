package com.yoshin.patient.repository;

import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.domain.RiskLevel;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientRepository extends JpaRepository<Patient, UUID> {

    Optional<Patient> findByUserIdAndDeletedAtIsNull(UUID userId);

    Optional<Patient> findByIdAndAssignedClinicianIdAndDeletedAtIsNull(UUID id, UUID assignedClinicianId);

    Page<Patient> findByAssignedClinicianIdAndDeletedAtIsNull(UUID clinicianId, Pageable pageable);

    List<Patient> findByAssignedClinicianIdAndDeletedAtIsNull(UUID clinicianId);

    Page<Patient> findByAssignedClinicianIdAndRiskLevelAndDeletedAtIsNull(
            UUID clinicianId, RiskLevel riskLevel, Pageable pageable);

    Page<Patient> findByDeletedAtIsNull(Pageable pageable);

    /** For /sync/pull: includes soft-deleted rows so the device can remove them. */
    Optional<Patient> findByIdAndUpdatedAtAfter(UUID id, Instant since);
}
