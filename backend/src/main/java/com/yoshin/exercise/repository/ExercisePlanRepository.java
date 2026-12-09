package com.yoshin.exercise.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.yoshin.exercise.domain.ExercisePlan;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExercisePlanRepository extends JpaRepository<ExercisePlan, UUID> {

    List<ExercisePlan> findByPatientIdAndDeletedAtIsNull(UUID patientId);

    Page<ExercisePlan> findByPatientIdAndDeletedAtIsNull(UUID patientId, Pageable pageable);

    List<ExercisePlan> findByPatientIdAndUpdatedAtAfter(UUID patientId, Instant since);
}
