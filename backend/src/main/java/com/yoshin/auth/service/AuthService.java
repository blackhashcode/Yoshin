package com.yoshin.auth.service;

import com.yoshin.auth.api.AuthDtos.MeResponse;
import com.yoshin.auth.api.AuthDtos.TokenResponse;
import com.yoshin.auth.domain.AppUser;
import com.yoshin.auth.domain.RefreshToken;
import com.yoshin.auth.domain.Role;
import com.yoshin.auth.repository.AppUserRepository;
import com.yoshin.auth.repository.RefreshTokenRepository;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.clinician.domain.Clinician;
import com.yoshin.clinician.repository.ClinicianRepository;
import com.yoshin.common.error.UnauthorizedException;
import com.yoshin.patient.domain.FamilyContact;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.repository.FamilyContactRepository;
import com.yoshin.patient.repository.PatientRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String INVALID_CREDENTIALS = "Invalid credentials";
    private static final Set<Role> PHONE_ROLES = Set.of(Role.PATIENT, Role.FAMILY);
    private static final Set<Role> STAFF_ROLES = Set.of(Role.CLINICIAN, Role.ADMIN);

    private final AppUserRepository users;
    private final PatientRepository patients;
    private final ClinicianRepository clinicians;
    private final FamilyContactRepository familyContacts;
    private final RefreshTokenRepository refreshTokens;
    private final TokenService tokens;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter limiter;
    private final Clock clock;
    /** Compared against when the user does not exist, so both paths take similar time. */
    private final String dummyHash;

    public AuthService(AppUserRepository users, PatientRepository patients, ClinicianRepository clinicians,
                       FamilyContactRepository familyContacts, RefreshTokenRepository refreshTokens,
                       TokenService tokens, PasswordEncoder passwordEncoder, LoginAttemptLimiter limiter, Clock clock) {
        this.users = users;
        this.patients = patients;
        this.clinicians = clinicians;
        this.familyContacts = familyContacts;
        this.refreshTokens = refreshTokens;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.limiter = limiter;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Transactional
    public TokenResponse patientLogin(String phone, String pin) {
        return login("phone:" + phone, users.findByPhone(phone), pin, PHONE_ROLES);
    }

    @Transactional
    public TokenResponse staffLogin(String email, String password) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return login("email:" + normalized, users.findByEmailIgnoreCase(normalized), password, STAFF_ROLES);
    }

    /**
     * Rotates the refresh token. Presenting a token that was already used (revoked) is treated as theft:
     * every refresh token of that user is revoked and they must log in again.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public TokenResponse refresh(String rawRefreshToken) {
        Instant now = clock.instant();
        RefreshToken token = refreshTokens.findByTokenHash(TokenService.sha256(rawRefreshToken))
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));
        if (token.getRevokedAt() != null) {
            log.warn("Revoked refresh token reused for user {}; revoking all sessions", token.getUserId());
            refreshTokens.revokeAllForUser(token.getUserId(), now);
            throw new UnauthorizedException("Invalid refresh token");
        }
        if (!token.isUsable(now)) {
            throw new UnauthorizedException("Invalid refresh token");
        }
        token.revoke(now);
        AppUser user = users.findById(token.getUserId())
                .filter(AppUser::isActive)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));
        return issueFor(user);
    }

    @Transactional(readOnly = true)
    public MeResponse me(CurrentUser current) {
        AppUser user = users.findById(current.userId())
                .filter(AppUser::isActive)
                .orElseThrow(() -> new UnauthorizedException("Account is not active"));
        return toMe(user, toCurrentUser(user));
    }

    private TokenResponse login(String limiterKey, Optional<AppUser> candidate, String secret, Set<Role> allowedRoles) {
        limiter.checkAllowed(limiterKey);
        AppUser user = candidate.orElse(null);
        boolean matches = passwordEncoder.matches(secret, user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !matches || !user.isActive() || !allowedRoles.contains(user.getRole())) {
            limiter.recordFailure(limiterKey);
            throw new UnauthorizedException(INVALID_CREDENTIALS);
        }
        limiter.recordSuccess(limiterKey);
        return issueFor(user);
    }

    private TokenResponse issueFor(AppUser user) {
        CurrentUser current = toCurrentUser(user);
        TokenService.IssuedTokens issued = tokens.issue(current);
        return new TokenResponse(issued.accessToken(), issued.refreshToken(), "Bearer",
                issued.expiresInSeconds(), toMe(user, current));
    }

    private CurrentUser toCurrentUser(AppUser user) {
        UUID patientId = null;
        UUID clinicianId = null;
        if (user.getRole() == Role.PATIENT) {
            patientId = patients.findByUserIdAndDeletedAtIsNull(user.getId()).map(Patient::getId)
                    .orElseThrow(() -> new UnauthorizedException(INVALID_CREDENTIALS));
        } else if (user.getRole() == Role.CLINICIAN) {
            clinicianId = clinicians.findByUserId(user.getId()).map(Clinician::getId)
                    .orElseThrow(() -> new UnauthorizedException(INVALID_CREDENTIALS));
        }
        return new CurrentUser(user.getId(), user.getRole(), patientId, clinicianId);
    }

    private MeResponse toMe(AppUser user, CurrentUser current) {
        List<UUID> linked = user.getRole() == Role.FAMILY
                ? familyContacts.findByUserId(user.getId()).stream()
                        .filter(FamilyContact::isReceivesAlerts)
                        .map(FamilyContact::getPatientId)
                        .distinct()
                        .toList()
                : List.of();
        return new MeResponse(user.getId(), user.getRole(), user.getDisplayName(), user.getPreferredLanguage(),
                user.getPhone(), user.getEmail(), current.patientId(), current.clinicianId(), linked);
    }
}
