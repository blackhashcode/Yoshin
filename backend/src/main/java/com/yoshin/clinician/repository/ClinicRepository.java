package com.yoshin.clinician.repository;

import com.yoshin.clinician.domain.Clinic;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClinicRepository extends JpaRepository<Clinic, UUID> {}
