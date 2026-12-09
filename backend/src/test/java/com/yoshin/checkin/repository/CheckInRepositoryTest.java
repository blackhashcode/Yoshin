package com.yoshin.checkin.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.checkin.domain.SymptomLevel;
import com.yoshin.clinician.domain.Clinic;
import com.yoshin.patient.domain.Patient;
import com.yoshin.support.RepositoryTest;
import com.yoshin.support.TestFixtures;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;

@RepositoryTest
class CheckInRepositoryTest {

    @Autowired CheckInRepository checkIns;
    @Autowired TestFixtures fixtures;
    @Autowired TestEntityManager em;
    @Autowired JdbcTemplate jdbc;

    Patient patient;
    final Instant day0 = Instant.parse("2026-12-01T03:00:00Z");

    @BeforeEach
    void setUp() {
        Clinic clinic = fixtures.clinic();
        patient = fixtures.patient(clinic, fixtures.clinician(clinic));
    }

    private CheckIn checkIn(int daysLater, int pain) {
        return CheckIn.builder(UUID.randomUUID(), patient.getId(), day0.plus(daysLater, ChronoUnit.DAYS))
                .pain(pain).breathlessness(SymptomLevel.NONE).fatigue(SymptomLevel.MILD)
                .heartRate(72).systolic(120).diastolic(80)
                .build();
    }

    @Test
    void storesAllFieldsWithClientId() {
        CheckIn saved = checkIns.saveAndFlush(checkIn(0, 3));
        em.clear();

        CheckIn loaded = checkIns.findById(saved.getId()).orElseThrow();
        assertThat(loaded.getPain()).isEqualTo(3);
        assertThat(loaded.getFatigue()).isEqualTo(SymptomLevel.MILD);
        assertThat(loaded.getSystolic()).isEqualTo((short) 120);
        assertThat(loaded.getCheckedInAt()).isEqualTo(day0);
        assertThat(loaded.isEmergencyFlag()).isFalse();
    }

    @Test
    void emergencyFlagIsChestPainOrSevereBreathlessness() {
        CheckIn chestPain = CheckIn.builder(UUID.randomUUID(), patient.getId(), day0).pain(8).chestPain(true).build();
        CheckIn severe = CheckIn.builder(UUID.randomUUID(), patient.getId(), day0)
                .pain(2).breathlessness(SymptomLevel.SEVERE).build();
        CheckIn mild = CheckIn.builder(UUID.randomUUID(), patient.getId(), day0)
                .pain(2).breathlessness(SymptomLevel.MILD).fatigue(SymptomLevel.SEVERE).build();

        assertThat(chestPain.isEmergencyFlag()).isTrue();
        assertThat(severe.isEmergencyFlag()).isTrue();
        assertThat(mild.isEmergencyFlag()).isFalse();
    }

    @Test
    void painOutsideZeroToTenIsRejected() {
        assertThatThrownBy(() -> checkIn(0, 11)).isInstanceOf(IllegalArgumentException.class);
        // the database enforces it too
        assertThatThrownBy(() -> jdbc.update("""
                insert into check_in (id, patient_id, checked_in_at, pain, breathlessness, fatigue, created_at, updated_at)
                values (?, ?, now(), 11, 'NONE', 'NONE', now(), now())""", UUID.randomUUID(), patient.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void historyIsPagedNewestFirstAndLatestIsFound() {
        for (int d = 0; d < 5; d++) {
            checkIns.save(checkIn(d, d));
        }
        em.flush();

        var page = checkIns.findByPatientIdAndDeletedAtIsNull(
                patient.getId(), PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "checkedInAt")));

        assertThat(page.getTotalElements()).isEqualTo(5);
        assertThat(page.getContent()).extracting(CheckIn::getPain).containsExactly(4, 3);
        assertThat(checkIns.findFirstByPatientIdAndDeletedAtIsNullOrderByCheckedInAtDesc(patient.getId()))
                .get().extracting(CheckIn::getPain).isEqualTo(4);
    }

    @Test
    void trendWindowIsOldestFirst() {
        checkIns.save(checkIn(0, 1));
        checkIns.save(checkIn(3, 5));
        checkIns.save(checkIn(2, 4));
        em.flush();

        List<CheckIn> window = checkIns.findByPatientIdAndCheckedInAtAfterAndDeletedAtIsNullOrderByCheckedInAtAsc(
                patient.getId(), day0.plus(1, ChronoUnit.DAYS));

        assertThat(window).extracting(CheckIn::getPain).containsExactly(4, 5);
    }
}
