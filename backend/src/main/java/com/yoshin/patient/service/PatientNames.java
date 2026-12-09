package com.yoshin.patient.service;

import com.yoshin.auth.domain.AppUser;
import com.yoshin.auth.repository.AppUserRepository;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.repository.PatientRepository;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Patient id → display name, in two queries for a whole page of rows. */
@Component
public class PatientNames {

    private final PatientRepository patients;
    private final AppUserRepository users;

    public PatientNames(PatientRepository patients, AppUserRepository users) {
        this.patients = patients;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public Map<UUID, String> of(Collection<UUID> patientIds) {
        if (patientIds.isEmpty()) {
            return Map.of();
        }
        var ps = patients.findAllById(new HashSet<>(patientIds));
        Map<UUID, String> userNames = users.findAllById(ps.stream().map(Patient::getUserId).toList()).stream()
                .collect(Collectors.toMap(AppUser::getId, AppUser::getDisplayName));
        return ps.stream().collect(Collectors.toMap(Patient::getId, p -> userNames.getOrDefault(p.getUserId(), "")));
    }
}
