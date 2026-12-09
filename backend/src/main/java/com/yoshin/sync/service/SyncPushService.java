package com.yoshin.sync.service;

import com.yoshin.checkin.api.CheckInDtos.CreateCheckInRequest;
import com.yoshin.checkin.service.CheckInService;
import com.yoshin.common.error.BadRequestException;
import com.yoshin.common.error.ConflictException;
import com.yoshin.common.error.NotFoundException;
import com.yoshin.exercise.api.ExerciseSessionDtos.CreateExerciseSessionRequest;
import com.yoshin.exercise.service.ExerciseSessionService;
import com.yoshin.patient.api.MedicationLogDtos.CreateMedicationLogRequest;
import com.yoshin.patient.service.MedicationLogService;
import com.yoshin.sync.api.SyncDtos.PushRequest;
import com.yoshin.sync.api.SyncDtos.PushResponse;
import com.yoshin.sync.api.SyncDtos.Rejected;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Stores a batch of offline records. Each item is validated and stored in its own transaction through the
 * same services as the single-record endpoints, so one bad item never blocks the rest and the rules run
 * exactly as they would online. Not transactional itself on purpose.
 */
@Service
public class SyncPushService {

    private static final Logger log = LoggerFactory.getLogger(SyncPushService.class);

    private final CheckInService checkIns;
    private final MedicationLogService medicationLogs;
    private final ExerciseSessionService exerciseSessions;
    private final Validator validator;
    private final Clock clock;

    public SyncPushService(CheckInService checkIns, MedicationLogService medicationLogs,
                           ExerciseSessionService exerciseSessions, Validator validator, Clock clock) {
        this.checkIns = checkIns;
        this.medicationLogs = medicationLogs;
        this.exerciseSessions = exerciseSessions;
        this.validator = validator;
        this.clock = clock;
    }

    public PushResponse push(UUID patientId, PushRequest req) {
        Instant serverTime = clock.instant();
        List<UUID> accepted = new ArrayList<>();
        List<Rejected> rejected = new ArrayList<>();

        for (CreateExerciseSessionRequest item : req.exerciseSessionsOrEmpty()) {
            store("exerciseSession", item, item == null ? null : item.id(), accepted, rejected,
                    i -> exerciseSessions.log(patientId, i));
        }
        for (CreateMedicationLogRequest item : req.medicationLogsOrEmpty()) {
            store("medicationLog", item, item == null ? null : item.id(), accepted, rejected,
                    i -> medicationLogs.log(patientId, i));
        }
        // oldest first, so trend rules see the days in order
        List<CreateCheckInRequest> ordered = req.checkInsOrEmpty().stream()
                .sorted(Comparator.nullsLast(Comparator.comparing(CreateCheckInRequest::checkedInAt,
                        Comparator.nullsLast(Comparator.naturalOrder()))))
                .toList();
        for (CreateCheckInRequest item : ordered) {
            store("checkIn", item, item == null ? null : item.id(), accepted, rejected,
                    i -> checkIns.submit(patientId, i));
        }
        return new PushResponse(accepted, rejected, serverTime);
    }

    private <T> void store(String kind, T item, UUID id, List<UUID> accepted, List<Rejected> rejected,
                           Consumer<T> action) {
        if (item == null) {
            rejected.add(new Rejected(null, kind + ": empty item"));
            return;
        }
        Set<ConstraintViolation<T>> violations = validator.validate(item);
        if (!violations.isEmpty()) {
            rejected.add(new Rejected(id, kind + ": " + violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; "))));
            return;
        }
        try {
            action.accept(item);
            accepted.add(id);
        } catch (BadRequestException | NotFoundException | ConflictException e) {
            rejected.add(new Rejected(id, kind + ": " + e.getMessage()));
        } catch (DataIntegrityViolationException e) {
            rejected.add(new Rejected(id, kind + ": conflicts with existing data"));
        } catch (RuntimeException e) {
            log.error("Sync push failed for {} {}", kind, id, e);
            rejected.add(new Rejected(id, kind + ": server error, retry later"));
        }
    }
}
