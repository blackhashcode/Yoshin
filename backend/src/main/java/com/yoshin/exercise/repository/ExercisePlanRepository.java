package com.yoshin.exercise.repository;

import com.yoshin.exercise.domain.ExercisePlan;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExercisePlanRepository extends JpaRepository<ExercisePlan, UUID> {

    List<ExercisePlan> findByPatientIdAndDeletedAtIsNull(UUID patientId);

    List<ExercisePlan> findByPatientIdAndUpdatedAtAfter(UUID patientId, Instant since);
}
