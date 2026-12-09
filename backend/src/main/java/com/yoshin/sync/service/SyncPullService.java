package com.yoshin.sync.service;

import com.yoshin.alert.domain.Alert;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.auth.domain.AppUser;
import com.yoshin.auth.domain.Role;
import com.yoshin.auth.repository.AppUserRepository;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.clinician.domain.Clinician;
import com.yoshin.clinician.repository.ClinicianRepository;
import com.yoshin.common.persistence.SyncedEntity;
import com.yoshin.exercise.domain.Exercise;
import com.yoshin.exercise.domain.ExercisePlan;
import com.yoshin.exercise.repository.ExercisePlanRepository;
import com.yoshin.exercise.repository.ExerciseRepository;
import com.yoshin.exercise.repository.ExerciseSessionRepository;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.repository.MedicationLogRepository;
import com.yoshin.patient.repository.MedicationRepository;
import com.yoshin.patient.repository.MedicationScheduleRepository;
import com.yoshin.patient.repository.PatientRepository;
import com.yoshin.patient.service.PatientAccessPolicy;
import com.yoshin.patient.service.PatientNames;
import com.yoshin.sync.api.SyncDtos.Changes;
import com.yoshin.sync.api.SyncDtos.PullResponse;
import com.yoshin.sync.api.SyncDtos.SyncAlert;
import com.yoshin.sync.api.SyncDtos.SyncCheckIn;
import com.yoshin.sync.api.SyncDtos.SyncExercisePlan;
import com.yoshin.sync.api.SyncDtos.SyncExerciseSession;
import com.yoshin.sync.api.SyncDtos.SyncMedication;
import com.yoshin.sync.api.SyncDtos.SyncMedicationLog;
import com.yoshin.sync.api.SyncDtos.SyncMedicationSchedule;
import com.yoshin.sync.api.SyncDtos.SyncPatient;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Changes for the device since a watermark.
 *
 * <ul>
 *   <li>{@code serverTime} is read before the queries; the client sends it back as the next {@code since}.</li>
 *   <li>Rows changed up to {@link #OVERLAP} before {@code since} are sent again, so a transaction that
 *       committed after the previous pull started is not missed. Clients upsert by id, so repeats are harmless.</li>
 *   <li>Without {@code since} (first sync): all current configuration (profile, medications, plan) and the last
 *       {@link #SNAPSHOT_HISTORY} of history; soft-deleted rows are left out.</li>
 * </ul>
 */
@Service
public class SyncPullService {

    static final Duration OVERLAP = Duration.ofSeconds(60);
    static final Duration SNAPSHOT_HISTORY = Duration.ofDays(90);
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};

    private final PatientRepository patients;
    private final AppUserRepository users;
    private final ClinicianRepository clinicians;
    private final MedicationRepository medications;
    private final MedicationScheduleRepository schedules;
    private final MedicationLogRepository medicationLogs;
    private final CheckInRepository checkIns;
    private final ExercisePlanRepository plans;
    private final ExerciseRepository exercises;
    private final ExerciseSessionRepository sessions;
    private final AlertRepository alerts;
    private final PatientAccessPolicy access;
    private final PatientNames patientNames;
    private final ObjectMapper json;
    private final Clock clock;

    public SyncPullService(PatientRepository patients, AppUserRepository users, ClinicianRepository clinicians,
                           MedicationRepository medications, MedicationScheduleRepository schedules,
                           MedicationLogRepository medicationLogs, CheckInRepository checkIns,
                           ExercisePlanRepository plans, ExerciseRepository exercises,
                           ExerciseSessionRepository sessions, AlertRepository alerts, PatientAccessPolicy access,
                           PatientNames patientNames, ObjectMapper json, Clock clock) {
        this.patients = patients;
        this.users = users;
        this.clinicians = clinicians;
        this.medications = medications;
        this.schedules = schedules;
        this.medicationLogs = medicationLogs;
        this.checkIns = checkIns;
        this.plans = plans;
        this.exercises = exercises;
        this.sessions = sessions;
        this.alerts = alerts;
        this.access = access;
        this.patientNames = patientNames;
        this.json = json;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PullResponse pull(CurrentUser user, Instant since) {
        Instant serverTime = clock.instant();
        boolean snapshot = since == null;
        Instant configSince = snapshot ? Instant.EPOCH : since.minus(OVERLAP);
        Instant historySince = snapshot ? serverTime.minus(SNAPSHOT_HISTORY) : since.minus(OVERLAP);

        List<SyncAlert> alertChanges = alerts(user, historySince, snapshot);
        if (user.role() != Role.PATIENT) {
            return new PullResponse(Changes.alertsOnly(alertChanges), serverTime);
        }

        UUID pid = user.patientId();
        Changes changes = new Changes(
                patients.findByIdAndUpdatedAtAfter(pid, configSince).stream()
                        .filter(keep(snapshot)).map(this::patient).toList(),
                medications.findByPatientIdAndUpdatedAtAfter(pid, configSince).stream().filter(keep(snapshot))
                        .map(m -> new SyncMedication(m.getId(), m.getName(), m.getDose(), m.getInstructions(),
                                m.isActive(), m.getUpdatedAt(), m.getDeletedAt()))
                        .toList(),
                schedules.findChangedForPatient(pid, configSince).stream().filter(keep(snapshot))
                        .map(s -> new SyncMedicationSchedule(s.getId(), s.getMedicationId(), s.getTimeOfDay(),
                                s.getDaysOfWeek(), s.getUpdatedAt(), s.getDeletedAt()))
                        .toList(),
                medicationLogs.findByPatientIdAndUpdatedAtAfter(pid, historySince).stream().filter(keep(snapshot))
                        .map(l -> new SyncMedicationLog(l.getId(), l.getMedicationScheduleId(), l.getScheduledFor(),
                                l.isTaken(), l.getLoggedAt(), l.getUpdatedAt(), l.getDeletedAt()))
                        .toList(),
                checkIns.findByPatientIdAndUpdatedAtAfter(pid, historySince).stream().filter(keep(snapshot))
                        .map(SyncPullService::checkIn).toList(),
                exercisePlans(pid, configSince, snapshot),
                sessions.findByPatientIdAndUpdatedAtAfter(pid, historySince).stream().filter(keep(snapshot))
                        .map(s -> new SyncExerciseSession(s.getId(), s.getExerciseId(), s.getStartedAt(),
                                s.isCompleted(), s.isSafetyCheckPassed(), s.getUpdatedAt(), s.getDeletedAt()))
                        .toList(),
                alertChanges);
        return new PullResponse(changes, serverTime);
    }

    private static <T extends SyncedEntity> java.util.function.Predicate<T> keep(boolean snapshot) {
        return e -> !snapshot || e.getDeletedAt() == null;
    }

    private SyncPatient patient(Patient p) {
        String name = users.findById(p.getUserId()).map(AppUser::getDisplayName).orElse(null);
        String clinicianName = p.getAssignedClinicianId() == null ? null
                : clinicians.findById(p.getAssignedClinicianId()).map(Clinician::getUserId)
                        .flatMap(users::findById).map(AppUser::getDisplayName).orElse(null);
        return new SyncPatient(p.getId(), name, p.getDateOfBirth(), p.getSex(), p.getSurgeryType(),
                p.getSurgeryDate(), p.getDischargeDate(), p.getRiskLevel(), p.getEmergencyPhone(), p.getTimezone(),
                clinicianName, p.getUpdatedAt(), p.getDeletedAt());
    }

    private static SyncCheckIn checkIn(CheckIn c) {
        return new SyncCheckIn(c.getId(), c.getCheckedInAt(), c.getPain(), c.getBreathlessness(), c.getFatigue(),
                c.getHeartRate() == null ? null : c.getHeartRate().intValue(),
                c.getSystolic() == null ? null : c.getSystolic().intValue(),
                c.getDiastolic() == null ? null : c.getDiastolic().intValue(),
                c.isChestPain(), c.isEmergencyFlag(), c.getNotes(), c.getSource(), c.getUpdatedAt(), c.getDeletedAt());
    }

    private List<SyncExercisePlan> exercisePlans(UUID patientId, Instant since, boolean snapshot) {
        List<ExercisePlan> changed = plans.findByPatientIdAndUpdatedAtAfter(patientId, since).stream()
                .filter(keep(snapshot)).toList();
        Map<UUID, Exercise> byId = exercises.findAllById(changed.stream().map(ExercisePlan::getExerciseId).toList())
                .stream().collect(Collectors.toMap(Exercise::getId, Function.identity()));
        return changed.stream().map(p -> {
            Exercise e = byId.get(p.getExerciseId());
            Map<String, String> title = new LinkedHashMap<>();
            title.put("en", e.getTitleEn());
            title.put("bn", e.getTitleBn());
            title.put("ja", e.getTitleJa());
            return new SyncExercisePlan(p.getId(), p.getExerciseId(), p.getFrequencyPerWeek(), p.isActive(), title,
                    e.getVideoUrl(), e.getDurationMinutes(), json.readTree(e.getSafetyQuestions()),
                    p.getUpdatedAt(), p.getDeletedAt());
        }).toList();
    }

    private List<SyncAlert> alerts(CurrentUser user, Instant since, boolean snapshot) {
        List<UUID> patientIds = access.alertPatientIds(user);
        if (patientIds.isEmpty()) {
            return List.of();
        }
        List<Object[]> rows = alerts.findChangedForRecipient(user.userId(), patientIds, since);
        Map<UUID, String> names = patientNames.of(patientIds);
        return rows.stream()
                .filter(r -> !snapshot || ((Alert) r[0]).getDeletedAt() == null)
                .map(r -> {
                    Alert a = (Alert) r[0];
                    return new SyncAlert(a.getId(), a.getPatientId(), names.get(a.getPatientId()), a.getType(),
                            a.getSeverity(), a.getMessageKey(), json.readValue(a.getDetails(), MAP), a.getStatus(),
                            a.getSourceCheckInId(), a.getCreatedAt(), a.getAcknowledgedAt(), a.getResolvedAt(),
                            (Instant) r[1], a.getUpdatedAt(), a.getDeletedAt());
                })
                .toList();
    }
}
