package com.yoshin.auth.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code yoshin.security.jwt.*}. The secret comes from the {@code JWT_SECRET} env var; startup fails
 * fast when it is missing or shorter than 32 bytes (HS256 needs a 256-bit key).
 */
@ConfigurationProperties("yoshin.security.jwt")
public record JwtProperties(String secret, String issuer, Duration accessTokenTtl, Duration refreshTokenTtl) {

    static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("yoshin.security.jwt.secret (JWT_SECRET) must be set to at least "
                    + MIN_SECRET_BYTES + " bytes");
        }
        issuer = issuer == null || issuer.isBlank() ? "yoshin" : issuer;
        accessTokenTtl = accessTokenTtl == null ? Duration.ofMinutes(15) : accessTokenTtl;
        refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(30) : refreshTokenTtl;
    }
}
