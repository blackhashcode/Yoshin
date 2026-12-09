package com.yoshin.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class JwtPropertiesTest {

    @Test
    void missingOrShortSecretFailsFast() {
        assertThatThrownBy(() -> new JwtProperties(null, null, null, null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtProperties("", null, null, null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtProperties("x".repeat(31), null, null, null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void defaultsApply() {
        JwtProperties props = new JwtProperties("x".repeat(32), null, null, null);

        assertThat(props.issuer()).isEqualTo("yoshin");
        assertThat(props.accessTokenTtl()).isEqualTo(Duration.ofMinutes(15));
        assertThat(props.refreshTokenTtl()).isEqualTo(Duration.ofDays(30));
    }
}
