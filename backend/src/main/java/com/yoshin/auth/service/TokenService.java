package com.yoshin.auth.service;

import com.yoshin.auth.domain.RefreshToken;
import com.yoshin.auth.repository.RefreshTokenRepository;
import com.yoshin.auth.security.CurrentUser;
import com.yoshin.auth.security.JwtConfig;
import com.yoshin.auth.security.JwtProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Issues short-lived JWT access tokens and opaque, hashed, rotating refresh tokens. */
@Service
public class TokenService {

    public record IssuedTokens(String accessToken, String refreshToken, long expiresInSeconds) {}

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtEncoder encoder;
    private final JwtProperties props;
    private final RefreshTokenRepository refreshTokens;
    private final Clock clock;

    public TokenService(JwtEncoder encoder, JwtProperties props, RefreshTokenRepository refreshTokens, Clock clock) {
        this.encoder = encoder;
        this.props = props;
        this.refreshTokens = refreshTokens;
        this.clock = clock;
    }

    /** Access token + a new refresh token stored (hashed) for this user. Caller must be in a transaction. */
    public IssuedTokens issue(CurrentUser user) {
        Instant now = clock.instant();
        String raw = newOpaqueToken();
        refreshTokens.save(new RefreshToken(user.userId(), sha256(raw), now.plus(props.refreshTokenTtl())));
        return new IssuedTokens(accessToken(user, now), raw, props.accessTokenTtl().toSeconds());
    }

    public String accessToken(CurrentUser user, Instant now) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .subject(user.userId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(props.accessTokenTtl()))
                .claim(JwtConfig.CLAIM_TOKEN_TYPE, JwtConfig.ACCESS_TOKEN_TYPE)
                .claim(JwtConfig.CLAIM_ROLE, user.role().name());
        if (user.patientId() != null) {
            claims.claim(JwtConfig.CLAIM_PATIENT_ID, user.patientId().toString());
        }
        if (user.clinicianId() != null) {
            claims.claim(JwtConfig.CLAIM_CLINICIAN_ID, user.clinicianId().toString());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    public static String sha256(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String newOpaqueToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
