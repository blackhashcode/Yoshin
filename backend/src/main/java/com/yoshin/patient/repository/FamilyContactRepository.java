package com.yoshin.patient.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.yoshin.patient.domain.FamilyContact;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FamilyContactRepository extends JpaRepository<FamilyContact, UUID> {

    List<FamilyContact> findByPatientId(UUID patientId);

    Page<FamilyContact> findByPatientId(UUID patientId, Pageable pageable);

    boolean existsByPatientIdAndPhone(UUID patientId, String phone);

    List<FamilyContact> findByUserId(UUID userId);

    List<FamilyContact> findByPatientIdAndReceivesAlertsIsTrueAndUserIdIsNotNull(UUID patientId);
}
