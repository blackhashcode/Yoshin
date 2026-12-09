package com.yoshin.exercise.repository;

import com.yoshin.exercise.domain.Exercise;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExerciseRepository extends JpaRepository<Exercise, UUID> {}
