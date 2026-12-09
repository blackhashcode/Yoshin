package com.yoshin.checkin.repository;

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

    /** Oldest first; used by trend charts and the worsening-trend rule. */
    List<CheckIn> findByPatientIdAndCheckedInAtAfterAndDeletedAtIsNullOrderByCheckedInAtAsc(
            UUID patientId, Instant since);

    List<CheckIn> findByPatientIdAndUpdatedAtAfter(UUID patientId, Instant since);
}
