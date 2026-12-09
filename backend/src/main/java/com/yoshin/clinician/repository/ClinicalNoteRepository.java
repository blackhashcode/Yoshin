package com.yoshin.clinician.repository;

import com.yoshin.clinician.domain.ClinicalNote;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClinicalNoteRepository extends JpaRepository<ClinicalNote, UUID> {

    Page<ClinicalNote> findByPatientId(UUID patientId, Pageable pageable);
}
