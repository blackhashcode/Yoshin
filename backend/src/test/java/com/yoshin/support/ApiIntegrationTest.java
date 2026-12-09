package com.yoshin.support;

import com.yoshin.TestcontainersConfiguration;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Full application + MockMvc against real PostgreSQL. Every test runs in a transaction that is rolled
 * back (MockMvc runs on the test thread, so requests see the test's data). All API tests share one
 * Spring context: keep this annotation identical everywhere.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test-probes")
@Import({TestcontainersConfiguration.class, TestAccounts.class})
@TestPropertySource(properties = {
        "yoshin.security.jwt.secret=test-secret-test-secret-test-secret-0123",
        // tests call ScheduledAlertService directly
        "yoshin.alerts.scheduler.enabled=false"})
@Transactional
public @interface ApiIntegrationTest {}
