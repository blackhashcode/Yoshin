package com.yoshin.patient.repository;

import com.yoshin.patient.domain.FamilyContact;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FamilyContactRepository extends JpaRepository<FamilyContact, UUID> {

    List<FamilyContact> findByPatientId(UUID patientId);

    List<FamilyContact> findByUserId(UUID userId);

    List<FamilyContact> findByPatientIdAndReceivesAlertsIsTrueAndUserIdIsNotNull(UUID patientId);
}
