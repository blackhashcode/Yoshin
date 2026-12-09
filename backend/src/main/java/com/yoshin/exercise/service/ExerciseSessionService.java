package com.yoshin.exercise.service;

import com.yoshin.common.error.ConflictException;
import com.yoshin.common.error.NotFoundException;
import com.yoshin.common.web.ClientTimestamps;
import com.yoshin.common.web.Upsert;
import com.yoshin.exercise.api.ExerciseSessionDtos.CreateExerciseSessionRequest;
import com.yoshin.exercise.api.ExerciseSessionDtos.ExerciseSessionResponse;
import com.yoshin.exercise.domain.ExerciseSession;
import com.yoshin.exercise.repository.ExerciseRepository;
import com.yoshin.exercise.repository.ExerciseSessionRepository;
import com.yoshin.patient.service.PatientLookup;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExerciseSessionService {

    private final ExerciseSessionRepository sessions;
    private final ExerciseRepository exercises;
    private final PatientLookup patients;
    private final ClientTimestamps timestamps;

    public ExerciseSessionService(ExerciseSessionRepository sessions, ExerciseRepository exercises,
                                  PatientLookup patients, ClientTimestamps timestamps) {
        this.sessions = sessions;
        this.exercises = exercises;
        this.patients = patients;
        this.timestamps = timestamps;
    }

    /** Idempotent on the client id. */
    @Transactional
    public Upsert<ExerciseSessionResponse> log(UUID patientId, CreateExerciseSessionRequest req) {
        patients.require(patientId);
        var existing = sessions.findById(req.id());
        if (existing.isPresent()) {
            if (!existing.get().getPatientId().equals(patientId)) {
                throw new ConflictException("A record with id " + req.id() + " already exists");
            }
            return new Upsert<>(toResponse(existing.get()), false);
        }
        if (!exercises.existsById(req.exerciseId())) {
            throw new NotFoundException("Exercise", req.exerciseId());
        }
        timestamps.requireNotInFuture("startedAt", req.startedAt());
        ExerciseSession saved = sessions.save(new ExerciseSession(req.id(), patientId, req.exerciseId(),
                req.startedAt(), req.completed(), req.safetyCheckPassed()));
        sessions.flush();
        return new Upsert<>(toResponse(saved), true);
    }

    static ExerciseSessionResponse toResponse(ExerciseSession s) {
        return new ExerciseSessionResponse(s.getId(), s.getExerciseId(), s.getStartedAt(), s.isCompleted(),
                s.isSafetyCheckPassed());
    }
}
