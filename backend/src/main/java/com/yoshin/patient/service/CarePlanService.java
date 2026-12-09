package com.yoshin.patient.service;

import com.yoshin.auth.domain.AppUser;
import com.yoshin.auth.domain.Role;
import com.yoshin.auth.repository.AppUserRepository;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.auth.service.InitialPinGenerator;
import com.yoshin.common.error.BadRequestException;
import com.yoshin.common.error.ConflictException;
import com.yoshin.common.error.NotFoundException;
import com.yoshin.common.pagination.PageResponse;
import com.yoshin.patient.api.CarePlanDtos.CreatedFamilyContact;
import com.yoshin.patient.api.CarePlanDtos.FamilyContactRequest;
import com.yoshin.patient.api.CarePlanDtos.FamilyContactResponse;
import com.yoshin.patient.api.CarePlanDtos.MedicationRequest;
import com.yoshin.patient.api.CarePlanDtos.MedicationResponse;
import com.yoshin.patient.api.CarePlanDtos.ScheduleRequest;
import com.yoshin.patient.api.CarePlanDtos.ScheduleResponse;
import com.yoshin.patient.domain.FamilyContact;
import com.yoshin.patient.domain.Medication;
import com.yoshin.patient.domain.MedicationSchedule;
import com.yoshin.patient.repository.FamilyContactRepository;
import com.yoshin.patient.repository.MedicationRepository;
import com.yoshin.patient.repository.MedicationScheduleRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** FR-13: medications (with schedules) and family contacts of an assigned patient. */
@Service
public class CarePlanService {

    private final MedicationRepository medications;
    private final MedicationScheduleRepository schedules;
    private final FamilyContactRepository contacts;
    private final AppUserRepository users;
    private final PatientAccessPolicy access;
    private final PasswordEncoder encoder;
    private final InitialPinGenerator pins;
    private final Clock clock;

    public CarePlanService(MedicationRepository medications, MedicationScheduleRepository schedules,
                           FamilyContactRepository contacts, AppUserRepository users, PatientAccessPolicy access,
                           PasswordEncoder encoder, InitialPinGenerator pins, Clock clock) {
        this.medications = medications;
        this.schedules = schedules;
        this.contacts = contacts;
        this.users = users;
        this.access = access;
        this.encoder = encoder;
        this.pins = pins;
        this.clock = clock;
    }

    // ---- medications ----

    @Transactional(readOnly = true)
    public PageResponse<MedicationResponse> medications(CurrentUser user, UUID patientId, Pageable pageable) {
        access.requireClinicalAccess(user, patientId);
        Page<Medication> page = medications.findByPatientIdAndDeletedAtIsNull(patientId, pageable);
        Map<UUID, List<MedicationSchedule>> byMed = schedules.findByMedicationIdInAndDeletedAtIsNull(
                        page.getContent().stream().map(Medication::getId).toList()).stream()
                .collect(Collectors.groupingBy(MedicationSchedule::getMedicationId));
        return PageResponse.of(page, m -> toResponse(m, byMed.getOrDefault(m.getId(), List.of())));
    }

    @Transactional
    public MedicationResponse addMedication(CurrentUser user, UUID patientId, MedicationRequest req) {
        access.requireClinicalAccess(user, patientId);
        requireUniqueTimes(req.schedules());
        Medication m = new Medication(patientId, req.name().trim(), req.dose().trim(), req.instructions());
        m.setActive(req.active() == null || req.active());
        medications.save(m);
        List<MedicationSchedule> saved = req.schedules().stream().map(s -> {
            if (s.id() != null) {
                throw new BadRequestException("A new medication cannot reference existing schedule ids");
            }
            return schedules.save(new MedicationSchedule(m.getId(), s.timeOfDay(), s.daysOfWeek()));
        }).toList();
        return toResponse(m, saved);
    }

    /** Replaces fields and schedules. Kept schedules keep their id (dose history); removed ones are soft-deleted. */
    @Transactional
    public MedicationResponse updateMedication(CurrentUser user, UUID patientId, UUID medicationId, MedicationRequest req) {
        Medication m = requireMedication(user, patientId, medicationId);
        requireUniqueTimes(req.schedules());
        m.setName(req.name().trim());
        m.setDose(req.dose().trim());
        m.setInstructions(req.instructions());
        m.setActive(req.active() == null || req.active());

        Map<UUID, MedicationSchedule> current = schedules.findByMedicationIdInAndDeletedAtIsNull(List.of(m.getId()))
                .stream().collect(Collectors.toMap(MedicationSchedule::getId, Function.identity()));
        Instant now = clock.instant();
        Set<UUID> kept = new HashSet<>();
        for (ScheduleRequest s : req.schedules()) {
            if (s.id() == null) {
                schedules.save(new MedicationSchedule(m.getId(), s.timeOfDay(), s.daysOfWeek()));
                continue;
            }
            MedicationSchedule existing = current.get(s.id());
            if (existing == null) {
                throw new BadRequestException("Schedule " + s.id() + " does not belong to this medication");
            }
            existing.setTimeOfDay(s.timeOfDay());
            existing.setDaysOfWeek(s.daysOfWeek());
            kept.add(s.id());
        }
        current.values().stream().filter(s -> !kept.contains(s.getId())).forEach(s -> s.softDelete(now));
        schedules.flush();
        return toResponse(m, schedules.findByMedicationIdInAndDeletedAtIsNull(List.of(m.getId())));
    }

    /** Soft delete, so devices remove it on their next sync. Dose history is kept. */
    @Transactional
    public void deleteMedication(CurrentUser user, UUID patientId, UUID medicationId) {
        Medication m = requireMedication(user, patientId, medicationId);
        Instant now = clock.instant();
        schedules.findByMedicationIdInAndDeletedAtIsNull(List.of(m.getId())).forEach(s -> s.softDelete(now));
        m.softDelete(now);
    }

    private Medication requireMedication(CurrentUser user, UUID patientId, UUID medicationId) {
        access.requireClinicalAccess(user, patientId);
        return medications.findById(medicationId)
                .filter(m -> m.getPatientId().equals(patientId) && m.getDeletedAt() == null)
                .orElseThrow(() -> new NotFoundException("Medication", medicationId));
    }

    private static void requireUniqueTimes(List<ScheduleRequest> requested) {
        long distinct = requested.stream().map(ScheduleRequest::timeOfDay).distinct().count();
        if (distinct != requested.size()) {
            throw new BadRequestException("Each schedule needs a different timeOfDay");
        }
    }

    private static MedicationResponse toResponse(Medication m, List<MedicationSchedule> ss) {
        return new MedicationResponse(m.getId(), m.getName(), m.getDose(), m.getInstructions(), m.isActive(),
                ss.stream().sorted(Comparator.comparing(MedicationSchedule::getTimeOfDay))
                        .map(s -> new ScheduleResponse(s.getId(), s.getTimeOfDay(), s.getDaysOfWeek())).toList(),
                m.getUpdatedAt());
    }

    // ---- family contacts ----

    @Transactional(readOnly = true)
    public PageResponse<FamilyContactResponse> contacts(CurrentUser user, UUID patientId, Pageable pageable) {
        access.requireClinicalAccess(user, patientId);
        return PageResponse.of(contacts.findByPatientId(patientId, pageable), CarePlanService::toResponse);
    }

    /**
     * Adds a contact. With {@code createLogin}: links the existing FAMILY account for the phone, or creates one
     * with a random PIN that is returned once. A phone that belongs to a non-FAMILY account is a conflict.
     */
    @Transactional
    public CreatedFamilyContact addContact(CurrentUser user, UUID patientId, FamilyContactRequest req) {
        access.requireClinicalAccess(user, patientId);
        if (contacts.existsByPatientIdAndPhone(patientId, req.phone())) {
            throw new ConflictException("This patient already has a contact with phone " + req.phone());
        }
        FamilyContact contact = new FamilyContact(patientId, req.name().trim(), req.phone(), req.relationship());
        contact.setReceivesAlerts(req.receivesAlerts() == null || req.receivesAlerts());

        String pin = null;
        if (Boolean.TRUE.equals(req.createLogin())) {
            var existing = users.findByPhone(req.phone());
            if (existing.isPresent()) {
                if (existing.get().getRole() != Role.FAMILY) {
                    throw new ConflictException("Phone " + req.phone() + " belongs to a non-family account");
                }
                contact.linkUser(existing.get().getId());
            } else {
                pin = pins.next();
                AppUser account = users.save(AppUser.withPhone(null, Role.FAMILY, req.phone(), req.name().trim(),
                        encoder.encode(pin)));
                contact.linkUser(account.getId());
            }
        }
        contacts.save(contact);
        return new CreatedFamilyContact(toResponse(contact), pin);
    }

    private static FamilyContactResponse toResponse(FamilyContact c) {
        return new FamilyContactResponse(c.getId(), c.getName(), c.getPhone(), c.getRelationship(),
                c.isReceivesAlerts(), c.getUserId() != null, c.getCreatedAt());
    }
}
