package com.yoshin.support;

import com.yoshin.auth.domain.AppUser;
import com.yoshin.auth.domain.Role;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.clinician.domain.Clinician;
import com.yoshin.patient.domain.Patient;
import java.util.UUID;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.context.TestComponent;

/** Builds the clinic → clinician → patient chain that most tables reference. */
@TestComponent
public class TestFixtures {

    private final TestEntityManager em;

    public TestFixtures(TestEntityManager em) {
        this.em = em;
    }

    public Clinic clinic() {
        return em.persist(new Clinic("Test Clinic", "Test Road 1"));
    }

    public Clinician clinician(Clinic clinic) {
        AppUser user = em.persist(AppUser.withEmail(null, Role.CLINICIAN, unique("doc") + "@test.local",
                "Dr. Test", "hash"));
        return em.persist(new Clinician(user.getId(), clinic.getId(), "Cardiology"));
    }

    public Patient patient(Clinic clinic, Clinician clinician) {
        AppUser user = em.persist(AppUser.withPhone(null, Role.PATIENT, uniquePhone(), "Test Patient", "hash"));
        return em.persist(new Patient(user.getId(), clinic.getId(), clinician == null ? null : clinician.getId()));
    }

    public static String uniquePhone() {
        return "+880" + String.format("%010d", Math.abs(UUID.randomUUID().getMostSignificantBits()) % 10_000_000_000L);
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
