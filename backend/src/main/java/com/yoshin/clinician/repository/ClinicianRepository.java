package com.yoshin.clinician.repository;

import com.yoshin.clinician.domain.Clinician;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClinicianRepository extends JpaRepository<Clinician, UUID> {

    Optional<Clinician> findByUserId(UUID userId);

    Page<Clinician> findByClinicId(UUID clinicId, Pageable pageable);
}
