package com.yoshin.clinician.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.clinician.domain.Clinic;
import com.yoshin.clinician.domain.ClinicalNote;
import com.yoshin.clinician.domain.Clinician;
import com.yoshin.clinician.domain.FollowUpTask;
import com.yoshin.clinician.domain.TaskStatus;
import com.yoshin.patient.domain.Patient;
import com.yoshin.support.RepositoryTest;
import com.yoshin.support.TestFixtures;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.PageRequest;

@RepositoryTest
class ClinicianRepositoriesTest {

    @Autowired ClinicianRepository clinicians;
    @Autowired ClinicalNoteRepository notes;
    @Autowired FollowUpTaskRepository tasks;
    @Autowired TestFixtures fixtures;
    @Autowired TestEntityManager em;

    @Test
    void clinicianIsFoundByUser() {
        Clinician c = fixtures.clinician(fixtures.clinic());
        em.flush();

        assertThat(clinicians.findByUserId(c.getUserId())).get().extracting(Clinician::getId).isEqualTo(c.getId());
    }

    @Test
    void notesAndTasksPerPatientAndClinician() {
        Clinic clinic = fixtures.clinic();
        Clinician c = fixtures.clinician(clinic);
        Patient p = fixtures.patient(clinic, c);
        notes.save(new ClinicalNote(p.getId(), c.getId(), "Patient reports good progress."));
        FollowUpTask open = tasks.save(new FollowUpTask(p.getId(), c.getId(), "Call about BP", LocalDate.now().plusDays(2)));
        FollowUpTask done = tasks.save(new FollowUpTask(p.getId(), c.getId(), "Review meds", LocalDate.now()));
        done.markDone(Instant.now());
        em.flush();
        em.clear();

        assertThat(notes.findByPatientId(p.getId(), PageRequest.of(0, 20)).getTotalElements()).isEqualTo(1);
        assertThat(tasks.findByClinicianIdAndStatus(c.getId(), TaskStatus.OPEN, PageRequest.of(0, 20)).getContent())
                .extracting(FollowUpTask::getId).containsExactly(open.getId());
        FollowUpTask loadedDone = tasks.findById(done.getId()).orElseThrow();
        assertThat(loadedDone.getStatus()).isEqualTo(TaskStatus.DONE);
        assertThat(loadedDone.getCompletedAt()).isNotNull();
    }
}
