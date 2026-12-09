package com.yoshin.exercise.repository;

import com.yoshin.exercise.domain.ExerciseSession;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExerciseSessionRepository extends JpaRepository<ExerciseSession, UUID> {

    Page<ExerciseSession> findByPatientIdAndDeletedAtIsNull(UUID patientId, Pageable pageable);

    long countByPatientIdAndCompletedIsTrueAndStartedAtAfterAndDeletedAtIsNull(UUID patientId, Instant since);

    List<ExerciseSession> findByPatientIdAndUpdatedAtAfter(UUID patientId, Instant since);
}
