package com.yoshin.alert.repository;

import com.yoshin.alert.domain.AlertSetting;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertSettingRepository extends JpaRepository<AlertSetting, UUID> {

    List<AlertSetting> findByClinicIdAndPatientIdIsNull(UUID clinicId);

    /** Clinic defaults plus this patient's overrides; the caller lets overrides win. */
    @Query("select s from AlertSetting s where s.clinicId = :clinicId "
            + "and (s.patientId is null or s.patientId = :patientId)")
    List<AlertSetting> findEffective(@Param("clinicId") UUID clinicId, @Param("patientId") UUID patientId);
}
