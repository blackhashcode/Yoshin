package com.yoshin.patient.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.yoshin.patient.domain.Medication;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicationRepository extends JpaRepository<Medication, UUID> {

    List<Medication> findByPatientIdAndDeletedAtIsNull(UUID patientId);

    Page<Medication> findByPatientIdAndDeletedAtIsNull(UUID patientId, Pageable pageable);

    List<Medication> findByPatientIdAndActiveIsTrueAndDeletedAtIsNull(UUID patientId);

    List<Medication> findByPatientIdAndUpdatedAtAfter(UUID patientId, Instant since);
}
