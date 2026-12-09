package com.yoshin.auth.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * Random 6-digit PINs for accounts a clinician creates (patients, family members). The PIN is returned once
 * to the clinician to hand over and only its BCrypt hash is stored.
 */
@Component
public class InitialPinGenerator {

    private final SecureRandom random = new SecureRandom();

    public String next() {
        return String.format("%06d", random.nextInt(1_000_000));
    }
}
