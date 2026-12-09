package com.yoshin.patient.service;

import com.yoshin.alert.domain.AlertSeverity;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.alert.service.DoseSlotCalculator;
import com.yoshin.alert.service.rules.DoseSlot;
import com.yoshin.auth.domain.AppUser;
import com.yoshin.auth.domain.Role;
import com.yoshin.auth.repository.AppUserRepository;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.auth.service.InitialPinGenerator;
import com.yoshin.checkin.api.CheckInDtos.CheckInResponse;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.repository.CheckInRepository;
import com.yoshin.checkin.service.CheckInService;
import com.yoshin.clinician.domain.Clinician;
import com.yoshin.clinician.repository.ClinicianRepository;
import com.yoshin.common.error.BadRequestException;
import com.yoshin.common.error.ConflictException;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.exercise.domain.ExercisePlan;
import com.yoshin.exercise.repository.ExercisePlanRepository;
import com.yoshin.exercise.repository.ExerciseSessionRepository;
import com.yoshin.patient.api.PatientDtos.PatientDetail;
import com.yoshin.patient.api.PatientDtos.PatientStats;
import com.yoshin.patient.api.PatientDtos.PatientSummary;
import com.yoshin.patient.api.PatientDtos.RegisterPatientRequest;
import com.yoshin.patient.api.PatientDtos.RegisteredPatient;
import com.yoshin.patient.api.PatientDtos.TrendMetric;
import com.yoshin.patient.api.PatientDtos.TrendPoint;
import com.yoshin.patient.api.PatientDtos.TrendResponse;
import com.yoshin.patient.api.PatientDtos.UpdatePatientRequest;
import com.yoshin.patient.domain.Medication;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.repository.MedicationLogRepository;
import com.yoshin.patient.repository.MedicationRepository;
import com.yoshin.patient.repository.MedicationScheduleRepository;
import com.yoshin.patient.repository.PatientRepository;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** FR-10, FR-11, FR-13 (profile part): the clinician's view of their assigned patients. */
@Service
public class ClinicianPatientService {

    static final Duration STATS_WINDOW = Duration.ofDays(7);
    public static final int MAX_TREND_DAYS = 365;

    private final PatientRepository patients;
    private final AppUserRepository users;
    private final ClinicianRepository clinicians;
    private final CheckInRepository checkIns;
    private final MedicationRepository medications;
    private final MedicationScheduleRepository schedules;
    private final MedicationLogRepository medicationLogs;
    private final ExercisePlanRepository plans;
    private final ExerciseSessionRepository sessions;
    private final AlertRepository alerts;
    private final PatientAccessPolicy access;
    private final PatientListQuery listQuery;
    private final PasswordEncoder encoder;
    private final InitialPinGenerator pins;
    private final Clock clock;
    private final Duration doseGrace;

    public ClinicianPatientService(PatientRepository patients, AppUserRepository users, ClinicianRepository clinicians,
                                   CheckInRepository checkIns, MedicationRepository medications,
                                   MedicationScheduleRepository schedules, MedicationLogRepository medicationLogs,
                                   ExercisePlanRepository plans, ExerciseSessionRepository sessions,
                                   AlertRepository alerts, PatientAccessPolicy access, PatientListQuery listQuery,
                                   PasswordEncoder encoder, InitialPinGenerator pins, Clock clock,
                                   @Value("${yoshin.alerts.dose-grace:PT2H}") Duration doseGrace) {
        this.patients = patients;
        this.users = users;
        this.clinicians = clinicians;
        this.checkIns = checkIns;
        this.medications = medications;
        this.schedules = schedules;
        this.medicationLogs = medicationLogs;
        this.plans = plans;
        this.sessions = sessions;
        this.alerts = alerts;
        this.access = access;
        this.listQuery = listQuery;
        this.encoder = encoder;
        this.pins = pins;
        this.clock = clock;
        this.doseGrace = doseGrace;
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientSummary> list(CurrentUser user, RiskLevel risk, String q, Pageable pageable) {
        return PageResponse.of(listQuery.find(user.clinicianId(), risk, q, pageable));
    }

    /** Creates the PATIENT login (random PIN) and the patient, assigned to the registering clinician. */
    @Transactional
    public RegisteredPatient register(CurrentUser user, RegisterPatientRequest req) {
        Clinician clinician = clinicians.findById(user.clinicianId()).orElseThrow();
        if (users.existsByPhone(req.phone())) {
            throw new ConflictException("An account with phone " + req.phone() + " already exists");
        }
        String pin = pins.next();
        AppUser account = AppUser.withPhone(null, Role.PATIENT, req.phone(), req.displayName().trim(), encoder.encode(pin));
        if (req.preferredLanguage() != null) {
            account.setPreferredLanguage(req.preferredLanguage());
        }
        users.save(account);

        Patient p = new Patient(account.getId(), clinician.getClinicId(), clinician.getId());
        p.setDateOfBirth(req.dateOfBirth());
        p.setSex(req.sex());
        p.setSurgeryType(req.surgeryType());
        p.setSurgeryDate(req.surgeryDate());
        p.setDischargeDate(req.dischargeDate());
        p.setEmergencyPhone(req.emergencyPhone());
        if (req.timezone() != null) {
            p.setTimezone(validZone(req.timezone()));
        }
        requireDischargeAfterSurgery(p);
        patients.save(p);
        return new RegisteredPatient(detail(p, account), pin);
    }

    @Transactional(readOnly = true)
    public PatientDetail get(CurrentUser user, UUID patientId) {
        Patient p = access.requireClinicalAccess(user, patientId);
        return detail(p, users.findById(p.getUserId()).orElseThrow());
    }

    @Transactional
    public PatientDetail update(CurrentUser user, UUID patientId, UpdatePatientRequest req) {
        Patient p = access.requireClinicalAccess(user, patientId);
        AppUser account = users.findById(p.getUserId()).orElseThrow();
        if (!req.phone().equals(account.getPhone()) && users.existsByPhone(req.phone())) {
            throw new ConflictException("An account with phone " + req.phone() + " already exists");
        }
        account.setPhone(req.phone());
        account.setDisplayName(req.displayName().trim());
        if (req.preferredLanguage() != null) {
            account.setPreferredLanguage(req.preferredLanguage());
        }
        p.setDateOfBirth(req.dateOfBirth());
        p.setSex(req.sex());
        p.setSurgeryType(req.surgeryType());
        p.setSurgeryDate(req.surgeryDate());
        p.setDischargeDate(req.dischargeDate());
        p.setEmergencyPhone(req.emergencyPhone());
        p.setTimezone(validZone(req.timezone() == null ? Patient.DEFAULT_TIMEZONE : req.timezone()));
        requireDischargeAfterSurgery(p);
        return detail(p, account);
    }

    @Transactional(readOnly = true)
    public PageResponse<CheckInResponse> checkIns(CurrentUser user, UUID patientId, Instant from, Instant to,
                                                  Pageable pageable) {
        access.requireClinicalAccess(user, patientId);
        Instant start = from == null ? Instant.EPOCH : from;
        Instant end = to == null ? clock.instant().plus(Duration.ofDays(1)) : to;
        if (start.isAfter(end)) {
            throw new BadRequestException("'from' must be before 'to'");
        }
        return PageResponse.of(checkIns.findByPatientIdAndCheckedInAtBetweenAndDeletedAtIsNull(patientId, start, end,
                pageable), CheckInService::toResponse);
    }

    /** Time series for the detail charts, oldest first. */
    @Transactional(readOnly = true)
    public TrendResponse trends(CurrentUser user, UUID patientId, TrendMetric metric, int days) {
        access.requireClinicalAccess(user, patientId);
        if (days < 1 || days > MAX_TREND_DAYS) {
            throw new BadRequestException("days must be between 1 and " + MAX_TREND_DAYS);
        }
        List<CheckIn> rows = checkIns.findByPatientIdAndCheckedInAtAfterAndDeletedAtIsNullOrderByCheckedInAtAsc(
                patientId, clock.instant().minus(Duration.ofDays(days)));
        List<TrendPoint> points = rows.stream()
                .map(c -> new TrendPoint(c.getCheckedInAt(), values(c, metric)))
                .filter(tp -> !tp.values().isEmpty())
                .toList();
        return new TrendResponse(metric, days, points);
    }

    private static Map<String, Integer> values(CheckIn c, TrendMetric metric) {
        Map<String, Integer> v = new LinkedHashMap<>();
        if (metric == null || metric == TrendMetric.PAIN) {
            v.put("pain", c.getPain());
        }
        if (metric == null || metric == TrendMetric.BREATHLESSNESS) {
            v.put("breathlessness", c.getBreathlessness().ordinal());
        }
        if (metric == null || metric == TrendMetric.FATIGUE) {
            v.put("fatigue", c.getFatigue().ordinal());
        }
        if ((metric == null || metric == TrendMetric.HEART_RATE) && c.getHeartRate() != null) {
            v.put("heartRate", c.getHeartRate().intValue());
        }
        if (metric == null || metric == TrendMetric.BLOOD_PRESSURE) {
            if (c.getSystolic() != null) {
                v.put("systolic", c.getSystolic().intValue());
            }
            if (c.getDiastolic() != null) {
                v.put("diastolic", c.getDiastolic().intValue());
            }
        }
        return v;
    }

    PatientDetail detail(Patient p, AppUser account) {
        String clinicianName = p.getAssignedClinicianId() == null ? null
                : clinicians.findById(p.getAssignedClinicianId()).map(Clinician::getUserId).flatMap(users::findById)
                        .map(AppUser::getDisplayName).orElse(null);
        return new PatientDetail(p.getId(), account.getDisplayName(), account.getPhone(), account.getPreferredLanguage(),
                p.getDateOfBirth(), p.getSex(), p.getSurgeryType(), p.getSurgeryDate(), p.getDischargeDate(),
                p.getEmergencyPhone(), p.getTimezone(), p.getRiskLevel(), p.getAssignedClinicianId(), clinicianName,
                p.getCreatedAt(), stats(p));
    }

    private PatientStats stats(Patient p) {
        Instant now = clock.instant();
        Instant from = now.minus(STATS_WINDOW);
        Instant last = checkIns.findFirstByPatientIdAndDeletedAtIsNullOrderByCheckedInAtDesc(p.getId())
                .map(CheckIn::getCheckedInAt).orElse(null);
        long recentCheckIns = checkIns.findByPatientIdAndCheckedInAtBetweenAndDeletedAtIsNull(p.getId(), from, now,
                Pageable.unpaged()).getTotalElements();

        List<UUID> medIds = medications.findByPatientIdAndActiveIsTrueAndDeletedAtIsNull(p.getId()).stream()
                .map(Medication::getId).toList();
        List<DoseSlot> doses = medIds.isEmpty() ? List.of() : DoseSlotCalculator.dueDoses(p.zoneId(), from, now,
                doseGrace, schedules.findByMedicationIdInAndDeletedAtIsNull(medIds),
                medicationLogs.findByPatientIdAndScheduledForBetweenAndDeletedAtIsNull(p.getId(), from, now));
        int taken = (int) doses.stream().filter(d -> !d.missed()).count();

        int planned = plans.findByPatientIdAndDeletedAtIsNull(p.getId()).stream()
                .filter(ExercisePlan::isActive).mapToInt(ExercisePlan::getFrequencyPerWeek).sum();
        long completed = sessions.countByPatientIdAndCompletedIsTrueAndStartedAtAfterAndDeletedAtIsNull(p.getId(), from);

        Map<AlertSeverity, Long> open = new EnumMap<>(AlertSeverity.class);
        for (AlertSeverity s : AlertSeverity.values()) {
            open.put(s, 0L);
        }
        alerts.findOpenSeverities(List.of(p.getId())).forEach(r -> open.merge((AlertSeverity) r[1], 1L, Long::sum));

        return new PatientStats(last, recentCheckIns, doses.size(), taken,
                doses.isEmpty() ? null : Math.round(1000.0 * taken / doses.size()) / 1000.0,
                completed, planned, open);
    }

    private static String validZone(String zone) {
        try {
            ZoneId.of(zone);
            return zone;
        } catch (DateTimeException e) {
            throw new BadRequestException("Unknown timezone '" + zone + "'");
        }
    }

    private static void requireDischargeAfterSurgery(Patient p) {
        if (p.getSurgeryDate() != null && p.getDischargeDate() != null && p.getDischargeDate().isBefore(p.getSurgeryDate())) {
            throw new BadRequestException("dischargeDate must not be before surgeryDate");
        }
    }
}
