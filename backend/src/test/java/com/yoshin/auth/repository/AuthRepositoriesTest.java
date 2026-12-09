package com.yoshin.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yoshin.auth.domain.AppUser;
import com.yoshin.auth.domain.Language;
import com.yoshin.auth.domain.RefreshToken;
import com.yoshin.auth.domain.Role;
import com.yoshin.support.RepositoryTest;
import com.yoshin.support.TestFixtures;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

@RepositoryTest
class AuthRepositoriesTest {

    @Autowired AppUserRepository users;
    @Autowired RefreshTokenRepository tokens;
    @Autowired TestEntityManager em;

    @Test
    void findsPatientByPhoneAndStaffByEmailIgnoringCase() {
        String phone = TestFixtures.uniquePhone();
        AppUser patient = users.save(AppUser.withPhone(null, Role.PATIENT, phone, "Rahim", "pin-hash"));
        users.save(AppUser.withEmail(null, Role.CLINICIAN, "Doc.Case@test.local", "Doc", "pw-hash"));
        em.flush();
        em.clear();

        assertThat(users.findByPhone(phone)).get().extracting(AppUser::getId).isEqualTo(patient.getId());
        assertThat(users.findByEmailIgnoreCase("doc.case@TEST.local")).isPresent();
        assertThat(users.existsByPhone(phone)).isTrue();
    }

    @Test
    void defaultsAndAuditingAreSet() {
        AppUser saved = users.saveAndFlush(AppUser.withPhone(null, Role.PATIENT, TestFixtures.uniquePhone(), "A", "h"));
        em.clear();

        AppUser loaded = users.findById(saved.getId()).orElseThrow();
        assertThat(loaded.getPreferredLanguage()).isEqualTo(Language.EN);
        assertThat(loaded.isActive()).isTrue();
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getUpdatedAt()).isNotNull();
        assertThat(loaded.isNew()).isFalse();
    }

    @Test
    void phoneIsUnique() {
        String phone = TestFixtures.uniquePhone();
        users.saveAndFlush(AppUser.withPhone(null, Role.PATIENT, phone, "A", "h"));

        assertThatThrownBy(() -> users.saveAndFlush(AppUser.withPhone(null, Role.FAMILY, phone, "B", "h")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void patientWithoutPhoneIsRejectedByDatabase() {
        assertThatThrownBy(() -> users.saveAndFlush(AppUser.withPhone(null, Role.PATIENT, null, "A", "h")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void revokesAllActiveTokensOfAUser() {
        AppUser user = users.save(AppUser.withPhone(null, Role.PATIENT, TestFixtures.uniquePhone(), "A", "h"));
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        tokens.save(new RefreshToken(user.getId(), "a".repeat(64), now.plus(Duration.ofDays(30))));
        tokens.save(new RefreshToken(user.getId(), "b".repeat(64), now.plus(Duration.ofDays(30))));
        em.flush();

        int revoked = tokens.revokeAllForUser(user.getId(), now);
        em.clear();

        assertThat(revoked).isEqualTo(2);
        RefreshToken token = tokens.findByTokenHash("a".repeat(64)).orElseThrow();
        assertThat(token.getRevokedAt()).isEqualTo(now);
        assertThat(token.isUsable(now)).isFalse();
        assertThat(tokens.revokeAllForUser(UUID.randomUUID(), now)).isZero();
    }
}
