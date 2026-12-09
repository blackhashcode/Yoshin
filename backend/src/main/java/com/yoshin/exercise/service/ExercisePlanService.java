package com.yoshin.exercise.service;

import com.yoshin.auth.security.CurrentUser;
import com.yoshin.common.error.BadRequestException;
import com.yoshin.common.error.ConflictException;
import com.yoshin.common.error.NotFoundException;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.exercise.api.ExercisePlanDtos.ExerciseResponse;
import com.yoshin.exercise.api.ExercisePlanDtos.PlanItemRequest;
import com.yoshin.exercise.api.ExercisePlanDtos.PlanItemResponse;
import com.yoshin.exercise.domain.Exercise;
import com.yoshin.exercise.domain.ExercisePlan;
import com.yoshin.exercise.repository.ExercisePlanRepository;
import com.yoshin.exercise.repository.ExerciseRepository;
import com.yoshin.patient.service.PatientAccessPolicy;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** The exercise catalogue and a patient's exercise plan (FR-4, FR-13). */
@Service
public class ExercisePlanService {

    private final ExercisePlanRepository plans;
    private final ExerciseRepository exercises;
    private final PatientAccessPolicy access;
    private final ObjectMapper json;
    private final Clock clock;

    public ExercisePlanService(ExercisePlanRepository plans, ExerciseRepository exercises, PatientAccessPolicy access,
                               ObjectMapper json, Clock clock) {
        this.plans = plans;
        this.exercises = exercises;
        this.access = access;
        this.json = json;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<ExerciseResponse> catalogue(Pageable pageable) {
        return PageResponse.of(exercises.findAll(pageable), this::toResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<PlanItemResponse> plan(CurrentUser user, UUID patientId, Pageable pageable) {
        access.requireClinicalAccess(user, patientId);
        Page<ExercisePlan> page = plans.findByPatientIdAndDeletedAtIsNull(patientId, pageable);
        Map<UUID, Exercise> byId = exercisesById(page.getContent().stream().map(ExercisePlan::getExerciseId).toList());
        return PageResponse.of(page, p -> toResponse(p, byId.get(p.getExerciseId())));
    }

    /** Adds one exercise; 409 if it is already in the plan. */
    @Transactional
    public PlanItemResponse add(CurrentUser user, UUID patientId, PlanItemRequest req) {
        access.requireClinicalAccess(user, patientId);
        Exercise exercise = exercises.findById(req.exerciseId())
                .orElseThrow(() -> new NotFoundException("Exercise", req.exerciseId()));
        boolean present = plans.findByPatientIdAndDeletedAtIsNull(patientId).stream()
                .anyMatch(p -> p.getExerciseId().equals(req.exerciseId()));
        if (present) {
            throw new ConflictException("This exercise is already in the plan; use PUT to change it");
        }
        ExercisePlan plan = plans.save(new ExercisePlan(patientId, req.exerciseId(), req.frequencyPerWeek()));
        return toResponse(plan, exercise);
    }

    /**
     * Replaces the plan: listed exercises are added or updated (and re-activated), exercises not listed are
     * soft-deleted so devices drop them on their next sync.
     */
    @Transactional
    public List<PlanItemResponse> replace(CurrentUser user, UUID patientId, List<PlanItemRequest> items) {
        access.requireClinicalAccess(user, patientId);
        Set<UUID> requested = items.stream().map(PlanItemRequest::exerciseId).collect(Collectors.toSet());
        if (requested.size() != items.size()) {
            throw new BadRequestException("Each exercise may appear only once");
        }
        Map<UUID, Exercise> byId = exercisesById(requested);
        requested.stream().filter(id -> !byId.containsKey(id)).findFirst().ifPresent(id -> {
            throw new NotFoundException("Exercise", id);
        });

        Map<UUID, ExercisePlan> current = plans.findByPatientIdAndDeletedAtIsNull(patientId).stream()
                .collect(Collectors.toMap(ExercisePlan::getExerciseId, Function.identity()));
        Instant now = clock.instant();
        current.values().stream().filter(p -> !requested.contains(p.getExerciseId())).forEach(p -> p.softDelete(now));
        List<ExercisePlan> result = items.stream().map(i -> {
            ExercisePlan p = current.get(i.exerciseId());
            if (p == null) {
                return plans.save(new ExercisePlan(patientId, i.exerciseId(), i.frequencyPerWeek()));
            }
            p.setFrequencyPerWeek(i.frequencyPerWeek());
            p.setActive(true);
            return p;
        }).toList();
        plans.flush();
        return result.stream().map(p -> toResponse(p, byId.get(p.getExerciseId()))).toList();
    }

    private Map<UUID, Exercise> exercisesById(Collection<UUID> ids) {
        return exercises.findAllById(ids).stream().collect(Collectors.toMap(Exercise::getId, Function.identity()));
    }

    private PlanItemResponse toResponse(ExercisePlan p, Exercise e) {
        return new PlanItemResponse(p.getId(), p.getFrequencyPerWeek(), p.isActive(), toResponse(e), p.getUpdatedAt());
    }

    private ExerciseResponse toResponse(Exercise e) {
        Map<String, String> title = new LinkedHashMap<>();
        title.put("en", e.getTitleEn());
        title.put("bn", e.getTitleBn());
        title.put("ja", e.getTitleJa());
        return new ExerciseResponse(e.getId(), title, e.getVideoUrl(), e.getDurationMinutes(),
                json.readTree(e.getSafetyQuestions()));
    }
}
