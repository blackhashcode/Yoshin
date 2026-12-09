package com.yoshin.exercise.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.clinician.domain.Clinic;
import com.yoshin.exercise.domain.Exercise;
import com.yoshin.exercise.domain.ExercisePlan;
import com.yoshin.exercise.domain.ExerciseSession;
import com.yoshin.patient.domain.Patient;
import com.yoshin.support.RepositoryTest;
import com.yoshin.support.TestFixtures;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.jdbc.core.JdbcTemplate;

@RepositoryTest
class ExerciseRepositoriesTest {

    @Autowired ExerciseRepository exercises;
    @Autowired ExercisePlanRepository plans;
    @Autowired ExerciseSessionRepository sessions;
    @Autowired TestFixtures fixtures;
    @Autowired TestEntityManager em;
    @Autowired JdbcTemplate jdbc;

    @Test
    void safetyQuestionsAreStoredAsJsonb() {
        Exercise e = new Exercise("Gentle walking", 15);
        e.setTitleBn("হালকা হাঁটা");
        e.setSafetyQuestions("[{\"key\":\"exercise.safety.chestPain\"}]");
        exercises.saveAndFlush(e);
        em.clear();

        String key = jdbc.queryForObject(
                "select safety_questions -> 0 ->> 'key' from exercise where id = ?", String.class, e.getId());
        assertThat(key).isEqualTo("exercise.safety.chestPain");
        Exercise loaded = exercises.findById(e.getId()).orElseThrow();
        assertThat(loaded.getTitleBn()).isEqualTo("হালকা হাঁটা");
        assertThat(loaded.getSafetyQuestions()).contains("exercise.safety.chestPain");
    }

    @Test
    void plansAndCompletedSessionsPerPatient() {
        Clinic clinic = fixtures.clinic();
        Patient p = fixtures.patient(clinic, fixtures.clinician(clinic));
        Exercise walking = exercises.save(new Exercise("Gentle walking", 15));
        plans.save(new ExercisePlan(p.getId(), walking.getId(), 5));
        Instant now = Instant.now();
        sessions.save(new ExerciseSession(UUID.randomUUID(), p.getId(), walking.getId(), now.minus(1, ChronoUnit.DAYS), true, true));
        sessions.save(new ExerciseSession(UUID.randomUUID(), p.getId(), walking.getId(), now.minus(2, ChronoUnit.DAYS), false, false));
        sessions.save(new ExerciseSession(UUID.randomUUID(), p.getId(), walking.getId(), now.minus(10, ChronoUnit.DAYS), true, true));
        em.flush();

        assertThat(plans.findByPatientIdAndDeletedAtIsNull(p.getId())).hasSize(1);
        assertThat(sessions.countByPatientIdAndCompletedIsTrueAndStartedAtAfterAndDeletedAtIsNull(
                p.getId(), now.minus(7, ChronoUnit.DAYS))).isEqualTo(1);
    }
}
