package com.yoshin.patient.service;

import com.yoshin.auth.domain.Role;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.error.NotFoundException;
import com.yoshin.patient.domain.FamilyContact;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.repository.FamilyContactRepository;
import com.yoshin.patient.repository.PatientRepository;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ownership rules from backend/CLAUDE.md, enforced on the server for every patient-scoped request:
 * <ul>
 *   <li>CLINICIAN: only patients assigned to them</li>
 *   <li>PATIENT: only themselves</li>
 *   <li>FAMILY: only the alerts of patients they are linked to (and set to receive alerts)</li>
 *   <li>ADMIN: no clinical data (manages accounts and assignments only)</li>
 * </ul>
 * Unknown or deleted patients give 404; existing patients the caller may not see give 403.
 */
@Service
@Transactional(readOnly = true)
public class PatientAccessPolicy {

    private final PatientRepository patients;
    private final FamilyContactRepository familyContacts;

    public PatientAccessPolicy(PatientRepository patients, FamilyContactRepository familyContacts) {
        this.patients = patients;
        this.familyContacts = familyContacts;
    }

    /** Check-ins, trends, medications, notes, tasks: the assigned clinician or the patient themselves. */
    public Patient requireClinicalAccess(CurrentUser user, UUID patientId) {
        Patient patient = load(patientId);
        boolean allowed = switch (user.role()) {
            case CLINICIAN -> Objects.equals(patient.getAssignedClinicianId(), user.clinicianId());
            case PATIENT -> Objects.equals(patient.getId(), user.patientId());
            case FAMILY, ADMIN -> false;
        };
        if (!allowed) {
            throw denied();
        }
        return patient;
    }

    /** Alerts: as clinical access, plus linked family members who receive alerts. */
    public Patient requireAlertAccess(CurrentUser user, UUID patientId) {
        Patient patient = load(patientId);
        boolean allowed = switch (user.role()) {
            case CLINICIAN -> Objects.equals(patient.getAssignedClinicianId(), user.clinicianId());
            case PATIENT -> Objects.equals(patient.getId(), user.patientId());
            case FAMILY -> alertPatientIds(user).contains(patientId);
            case ADMIN -> false;
        };
        if (!allowed) {
            throw denied();
        }
        return patient;
    }

    /** Patients whose alerts a PATIENT or FAMILY user may read (for {@code /me/alerts}). */
    public List<UUID> alertPatientIds(CurrentUser user) {
        if (user.is(Role.PATIENT)) {
            return user.patientId() == null ? List.of() : List.of(user.patientId());
        }
        if (user.is(Role.FAMILY)) {
            return familyContacts.findByUserId(user.userId()).stream()
                    .filter(FamilyContact::isReceivesAlerts)
                    .map(FamilyContact::getPatientId)
                    .distinct()
                    .toList();
        }
        return List.of();
    }

    private Patient load(UUID patientId) {
        return patients.findById(patientId)
                .filter(p -> !p.isDeleted())
                .orElseThrow(() -> new NotFoundException("Patient", patientId));
    }

    private static AccessDeniedException denied() {
        return new AccessDeniedException("You do not have access to this patient");
    }
}
