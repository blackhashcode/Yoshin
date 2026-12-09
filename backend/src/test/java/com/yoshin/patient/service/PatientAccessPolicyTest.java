package com.yoshin.patient.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.yoshin.auth.domain.Role;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.error.NotFoundException;
import com.yoshin.patient.domain.FamilyContact;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.repository.FamilyContactRepository;
import com.yoshin.patient.repository.PatientRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class PatientAccessPolicyTest {

    final PatientRepository patients = mock(PatientRepository.class);
    final FamilyContactRepository contacts = mock(FamilyContactRepository.class);
    final PatientAccessPolicy policy = new PatientAccessPolicy(patients, contacts);

    final UUID clinicianId = UUID.randomUUID();
    final UUID familyUserId = UUID.randomUUID();
    Patient patient;

    @BeforeEach
    void setUp() {
        patient = new Patient(UUID.randomUUID(), UUID.randomUUID(), clinicianId);
        when(patients.findById(patient.getId())).thenReturn(Optional.of(patient));
    }

    private CurrentUser clinician(UUID id) {
        return new CurrentUser(UUID.randomUUID(), Role.CLINICIAN, null, id);
    }

    private CurrentUser patientUser(UUID patientId) {
        return new CurrentUser(UUID.randomUUID(), Role.PATIENT, patientId, null);
    }

    private CurrentUser family() {
        return new CurrentUser(familyUserId, Role.FAMILY, null, null);
    }

    private void linkFamily(boolean receivesAlerts) {
        FamilyContact contact = new FamilyContact(patient.getId(), "Sumi", "+8801710000001", "Spouse");
        contact.linkUser(familyUserId);
        contact.setReceivesAlerts(receivesAlerts);
        when(contacts.findByUserId(familyUserId)).thenReturn(List.of(contact));
    }

    @Test
    void assignedClinicianHasClinicalAndAlertAccess() {
        assertThat(policy.requireClinicalAccess(clinician(clinicianId), patient.getId())).isSameAs(patient);
        assertThat(policy.requireAlertAccess(clinician(clinicianId), patient.getId())).isSameAs(patient);
    }

    @Test
    void otherClinicianIsDenied() {
        assertThatThrownBy(() -> policy.requireClinicalAccess(clinician(UUID.randomUUID()), patient.getId()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void unassignedPatientIsDeniedToEveryClinician() {
        Patient unassigned = new Patient(UUID.randomUUID(), UUID.randomUUID(), null);
        when(patients.findById(unassigned.getId())).thenReturn(Optional.of(unassigned));

        assertThatThrownBy(() -> policy.requireClinicalAccess(clinician(clinicianId), unassigned.getId()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void patientSeesOnlyThemselves() {
        assertThat(policy.requireClinicalAccess(patientUser(patient.getId()), patient.getId())).isSameAs(patient);
        assertThatThrownBy(() -> policy.requireClinicalAccess(patientUser(UUID.randomUUID()), patient.getId()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void linkedFamilyGetsAlertsButNotClinicalData() {
        linkFamily(true);

        assertThat(policy.requireAlertAccess(family(), patient.getId())).isSameAs(patient);
        assertThatThrownBy(() -> policy.requireClinicalAccess(family(), patient.getId()))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(policy.alertPatientIds(family())).containsExactly(patient.getId());
    }

    @Test
    void familyNotReceivingAlertsIsDenied() {
        linkFamily(false);

        assertThatThrownBy(() -> policy.requireAlertAccess(family(), patient.getId()))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(policy.alertPatientIds(family())).isEmpty();
    }

    @Test
    void adminHasNoClinicalAccess() {
        CurrentUser admin = new CurrentUser(UUID.randomUUID(), Role.ADMIN, null, null);

        assertThatThrownBy(() -> policy.requireClinicalAccess(admin, patient.getId()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> policy.requireAlertAccess(admin, patient.getId()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void unknownOrDeletedPatientIsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(patients.findById(unknown)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> policy.requireClinicalAccess(clinician(clinicianId), unknown))
                .isInstanceOf(NotFoundException.class);

        patient.softDelete(Instant.now());
        assertThatThrownBy(() -> policy.requireClinicalAccess(clinician(clinicianId), patient.getId()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void patientAlertIdsAreOwnPatientOnly() {
        assertThat(policy.alertPatientIds(patientUser(patient.getId()))).containsExactly(patient.getId());
        assertThat(policy.alertPatientIds(clinician(clinicianId))).isEmpty();
    }
}
