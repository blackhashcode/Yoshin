package com.yoshin.patient.repository;

import com.yoshin.patient.domain.MedicationSchedule;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MedicationScheduleRepository extends JpaRepository<MedicationSchedule, UUID> {

    List<MedicationSchedule> findByMedicationIdInAndDeletedAtIsNull(Collection<UUID> medicationIds);

    @Query("""
            select s from MedicationSchedule s
            join Medication m on m.id = s.medicationId
            where m.patientId = :patientId and s.updatedAt > :since
            """)
    List<MedicationSchedule> findChangedForPatient(@Param("patientId") UUID patientId, @Param("since") Instant since);
}
