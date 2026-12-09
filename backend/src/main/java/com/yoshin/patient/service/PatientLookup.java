package com.yoshin.patient.service;

import com.yoshin.common.error.NotFoundException;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.repository.PatientRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Loads a patient that must exist and not be soft-deleted. Does not check access: callers do. */
@Service
public class PatientLookup {

    private final PatientRepository patients;

    public PatientLookup(PatientRepository patients) {
        this.patients = patients;
    }

    @Transactional(readOnly = true)
    public Patient require(UUID patientId) {
        return patients.findById(patientId)
                .filter(p -> !p.isDeleted())
                .orElseThrow(() -> new NotFoundException("Patient", patientId));
    }
}
