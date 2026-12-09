package com.yoshin.checkin.repository;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import java.util.Collection;
import com.yoshin.checkin.domain.CheckIn;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckInRepository extends JpaRepository<CheckIn, UUID> {

    Page<CheckIn> findByPatientIdAndDeletedAtIsNull(UUID patientId, Pageable pageable);

    Page<CheckIn> findByPatientIdAndCheckedInAtBetweenAndDeletedAtIsNull(
            UUID patientId, Instant from, Instant to, Pageable pageable);

    Optional<CheckIn> findFirstByPatientIdAndDeletedAtIsNullOrderByCheckedInAtDesc(UUID patientId);

    /** Latest check-in time per patient (patients without check-ins are absent). */
    @Query("""
            select c.patientId, max(c.checkedInAt) from CheckIn c
            where c.patientId in :patientIds and c.deletedAt is null
            group by c.patientId
            """)
    List<Object[]> findLatestCheckInTimes(@Param("patientIds") Collection<UUID> patientIds);

    /** Oldest first; used by trend charts and the worsening-trend rule. */
    List<CheckIn> findByPatientIdAndCheckedInAtAfterAndDeletedAtIsNullOrderByCheckedInAtAsc(
            UUID patientId, Instant since);

    List<CheckIn> findByPatientIdAndUpdatedAtAfter(UUID patientId, Instant since);
}
