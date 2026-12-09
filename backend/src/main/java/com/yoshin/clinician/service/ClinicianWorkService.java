package com.yoshin.clinician.service;

import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.auth.domain.AppUser;
import com.yoshin.auth.repository.AppUserRepository;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.clinician.api.ClinicianWorkDtos.CreateNoteRequest;
import com.yoshin.clinician.api.ClinicianWorkDtos.CreateTaskRequest;
import com.yoshin.clinician.api.ClinicianWorkDtos.DashboardSummary;
import com.yoshin.clinician.api.ClinicianWorkDtos.NoteResponse;
import com.yoshin.clinician.api.ClinicianWorkDtos.TaskResponse;
import com.yoshin.clinician.api.ClinicianWorkDtos.UpdateTaskRequest;
import com.yoshin.clinician.domain.ClinicalNote;
import com.yoshin.clinician.domain.Clinician;
import com.yoshin.clinician.domain.FollowUpTask;
import com.yoshin.clinician.domain.TaskStatus;
import com.yoshin.clinician.repository.ClinicalNoteRepository;
import com.yoshin.clinician.repository.ClinicianRepository;
import com.yoshin.clinician.repository.FollowUpTaskRepository;
import com.yoshin.common.error.NotFoundException;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.repository.PatientRepository;
import com.yoshin.patient.service.PatientAccessPolicy;
import com.yoshin.patient.service.PatientNames;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClinicianWorkService {

    private final ClinicalNoteRepository notes;
    private final FollowUpTaskRepository tasks;
    private final ClinicianRepository clinicians;
    private final AppUserRepository users;
    private final PatientRepository patients;
    private final CheckInRepository checkIns;
    private final AlertRepository alerts;
    private final PatientAccessPolicy access;
    private final PatientNames names;
    private final Clock clock;

    public ClinicianWorkService(ClinicalNoteRepository notes, FollowUpTaskRepository tasks,
                                ClinicianRepository clinicians, AppUserRepository users, PatientRepository patients,
                                CheckInRepository checkIns, AlertRepository alerts, PatientAccessPolicy access,
                                PatientNames names, Clock clock) {
        this.notes = notes;
        this.tasks = tasks;
        this.clinicians = clinicians;
        this.users = users;
        this.patients = patients;
        this.checkIns = checkIns;
        this.alerts = alerts;
        this.access = access;
        this.names = names;
        this.clock = clock;
    }

    // ---- notes ----

    @Transactional(readOnly = true)
    public PageResponse<NoteResponse> notes(CurrentUser user, UUID patientId, Pageable pageable) {
        access.requireClinicalAccess(user, patientId);
        Page<ClinicalNote> page = notes.findByPatientId(patientId, pageable);
        Map<UUID, String> authors = clinicianNames(page.getContent().stream().map(ClinicalNote::getClinicianId).toList());
        return PageResponse.of(page, n -> toResponse(n, authors.get(n.getClinicianId())));
    }

    @Transactional
    public NoteResponse addNote(CurrentUser user, UUID patientId, CreateNoteRequest req) {
        access.requireClinicalAccess(user, patientId);
        ClinicalNote note = notes.save(new ClinicalNote(patientId, user.clinicianId(), req.body().trim()));
        return toResponse(note, clinicianNames(List.of(user.clinicianId())).get(user.clinicianId()));
    }

    private Map<UUID, String> clinicianNames(List<UUID> clinicianIds) {
        List<Clinician> cs = clinicians.findAllById(clinicianIds.stream().distinct().toList());
        Map<UUID, String> userNames = users.findAllById(cs.stream().map(Clinician::getUserId).toList()).stream()
                .collect(Collectors.toMap(AppUser::getId, AppUser::getDisplayName));
        return cs.stream().collect(Collectors.toMap(Clinician::getId, c -> userNames.getOrDefault(c.getUserId(), "")));
    }

    private static NoteResponse toResponse(ClinicalNote n, String author) {
        return new NoteResponse(n.getId(), n.getPatientId(), n.getClinicianId(), author, n.getBody(), n.getCreatedAt());
    }

    // ---- tasks ----

    /** The clinician's own tasks. */
    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> tasks(CurrentUser user, TaskStatus status, UUID patientId, Pageable pageable) {
        Page<FollowUpTask> page = tasks.findForClinician(user.clinicianId(), status, patientId, pageable);
        Map<UUID, String> byPatient = names.of(page.getContent().stream().map(FollowUpTask::getPatientId).toList());
        LocalDate today = today();
        return PageResponse.of(page, t -> toResponse(t, byPatient.get(t.getPatientId()), today));
    }

    @Transactional
    public TaskResponse addTask(CurrentUser user, CreateTaskRequest req) {
        access.requireClinicalAccess(user, req.patientId());
        FollowUpTask task = tasks.save(new FollowUpTask(req.patientId(), user.clinicianId(), req.title().trim(), req.dueDate()));
        return toResponse(task, names.of(List.of(task.getPatientId())).get(task.getPatientId()), today());
    }

    /** Only the clinician's own tasks; anyone else's is 404. */
    @Transactional
    public TaskResponse updateTask(CurrentUser user, UUID taskId, UpdateTaskRequest req) {
        FollowUpTask task = tasks.findById(taskId)
                .filter(t -> t.getClinicianId().equals(user.clinicianId()))
                .orElseThrow(() -> new NotFoundException("Task", taskId));
        if (req.title() != null) {
            task.setTitle(req.title().trim());
        }
        if (req.dueDate() != null) {
            task.setDueDate(req.dueDate());
        }
        if (req.status() == TaskStatus.DONE) {
            task.markDone(clock.instant());
        } else if (req.status() == TaskStatus.OPEN) {
            task.reopen();
        }
        tasks.flush();
        return toResponse(task, names.of(List.of(task.getPatientId())).get(task.getPatientId()), today());
    }

    /** Clinic-level "today" for due dates: the server clock's date in UTC. */
    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), java.time.ZoneOffset.UTC);
    }

    private static TaskResponse toResponse(FollowUpTask t, String patientName, LocalDate today) {
        boolean overdue = t.getStatus() == TaskStatus.OPEN && t.getDueDate().isBefore(today);
        return new TaskResponse(t.getId(), t.getPatientId(), patientName, t.getTitle(), t.getDueDate(), t.getStatus(),
                t.getCompletedAt(), overdue, t.getCreatedAt());
    }

    // ---- dashboard ----

    @Transactional(readOnly = true)
    public DashboardSummary summary(CurrentUser user) {
        List<Patient> mine = patients.findByAssignedClinicianIdAndDeletedAtIsNull(user.clinicianId());
        List<UUID> ids = mine.stream().map(Patient::getId).toList();

        Map<RiskLevel, Long> byRisk = new EnumMap<>(RiskLevel.class);
        for (RiskLevel r : RiskLevel.values()) {
            byRisk.put(r, 0L);
        }
        mine.forEach(p -> byRisk.merge(p.getRiskLevel(), 1L, Long::sum));

        Map<AlertSeverity, Long> openAlerts = new EnumMap<>(AlertSeverity.class);
        for (AlertSeverity s : AlertSeverity.values()) {
            openAlerts.put(s, 0L);
        }

        long checkedInToday = 0;
        if (!ids.isEmpty()) {
            Map<UUID, Instant> latest = checkIns.findLatestCheckInTimes(ids).stream()
                    .collect(Collectors.toMap(r -> (UUID) r[0], r -> (Instant) r[1]));
            Instant now = clock.instant();
            Map<UUID, Patient> byId = mine.stream().collect(Collectors.toMap(Patient::getId, Function.identity()));
            checkedInToday = latest.entrySet().stream().filter(e -> {
                var zone = byId.get(e.getKey()).zoneId();
                return e.getValue().atZone(zone).toLocalDate().equals(now.atZone(zone).toLocalDate());
            }).count();
            alerts.findOpenSeverities(ids).forEach(r -> openAlerts.merge((AlertSeverity) r[1], 1L, Long::sum));
        }

        long total = mine.size();
        return new DashboardSummary(total, byRisk, checkedInToday,
                total == 0 ? null : Math.round(1000.0 * checkedInToday / total) / 1000.0,
                total - checkedInToday, openAlerts,
                tasks.countByClinicianIdAndStatus(user.clinicianId(), TaskStatus.OPEN),
                tasks.countByClinicianIdAndStatusAndDueDateBefore(user.clinicianId(), TaskStatus.OPEN, today()));
    }
}
