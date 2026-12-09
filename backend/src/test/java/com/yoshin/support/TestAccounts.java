package com.yoshin.support;

import com.yoshin.auth.domain.AppUser;
import com.yoshin.auth.domain.Role;
import com.yoshin.auth.repository.AppUserRepository;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.auth.service.TokenService;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.clinician.domain.Clinician;
import com.yoshin.clinician.repository.ClinicRepository;
import com.yoshin.clinician.repository.ClinicianRepository;
import com.yoshin.patient.domain.FamilyContact;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.repository.FamilyContactRepository;
import com.yoshin.patient.repository.PatientRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Creates users of every role (inside the test's transaction) and mints access tokens for them. */
@TestComponent
public class TestAccounts {

    public static final String PIN = "1234";
    public static final String PASSWORD = "correct-horse-battery";

    public record Account(AppUser user, CurrentUser current, String phone, String email) {}

    private final AppUserRepository users;
    private final ClinicRepository clinics;
    private final ClinicianRepository clinicians;
    private final PatientRepository patients;
    private final FamilyContactRepository familyContacts;
    private final PasswordEncoder encoder;
    private final TokenService tokens;

    public TestAccounts(AppUserRepository users, ClinicRepository clinics, ClinicianRepository clinicians,
                        PatientRepository patients, FamilyContactRepository familyContacts,
                        PasswordEncoder encoder, TokenService tokens) {
        this.users = users;
        this.clinics = clinics;
        this.clinicians = clinicians;
        this.patients = patients;
        this.familyContacts = familyContacts;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    public Clinic clinic() {
        return clinics.save(new Clinic("Test Clinic", null));
    }

    public Account clinician(Clinic clinic) {
        String email = "doc-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
        AppUser user = users.save(AppUser.withEmail(null, Role.CLINICIAN, email, "Dr. Test", encoder.encode(PASSWORD)));
        Clinician c = clinicians.save(new Clinician(user.getId(), clinic.getId(), null));
        return new Account(user, new CurrentUser(user.getId(), Role.CLINICIAN, null, c.getId()), null, email);
    }

    public Account admin() {
        String email = "admin-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
        AppUser user = users.save(AppUser.withEmail(null, Role.ADMIN, email, "Admin", encoder.encode(PASSWORD)));
        return new Account(user, new CurrentUser(user.getId(), Role.ADMIN, null, null), null, email);
    }

    public Account patient(Clinic clinic, Account clinician) {
        String phone = TestFixtures.uniquePhone();
        AppUser user = users.save(AppUser.withPhone(null, Role.PATIENT, phone, "Patient", encoder.encode(PIN)));
        Patient p = patients.save(new Patient(user.getId(), clinic.getId(),
                clinician == null ? null : clinician.current().clinicianId()));
        return new Account(user, new CurrentUser(user.getId(), Role.PATIENT, p.getId(), null), phone, null);
    }

    /** A FAMILY user linked to the given patient (receives alerts unless {@code receivesAlerts} is false). */
    public Account family(Account patient, boolean receivesAlerts) {
        String phone = TestFixtures.uniquePhone();
        AppUser user = users.save(AppUser.withPhone(null, Role.FAMILY, phone, "Family", encoder.encode(PIN)));
        if (patient != null) {
            FamilyContact contact = new FamilyContact(patient.current().patientId(), "Family", phone, "Spouse");
            contact.linkUser(user.getId());
            contact.setReceivesAlerts(receivesAlerts);
            familyContacts.save(contact);
        }
        return new Account(user, new CurrentUser(user.getId(), Role.FAMILY, null, null), phone, null);
    }

    public String bearer(Account account) {
        return "Bearer " + tokens.accessToken(account.current(), Instant.now());
    }
}
