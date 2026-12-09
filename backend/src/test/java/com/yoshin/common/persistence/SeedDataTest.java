package com.yoshin.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * The local-profile seed applies on top of the schema, matches the documented sample set and is idempotent.
 * Uses its own container so the sample rows never leak into other tests.
 */
@Testcontainers(disabledWithoutDocker = true)
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.flyway.locations=classpath:db/migration,classpath:db/seed")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SeedDataTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class SeedContainer {
        @Bean
        @ServiceConnection
        PostgreSQLContainer seedPostgres() {
            return new PostgreSQLContainer(DockerImageName.parse("postgres:16"));
        }
    }

    @Autowired
    JdbcTemplate jdbc;

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    @Test
    void seedMatchesTheDocumentedSampleSet() {
        assertThat(count("select count(*) from clinic")).isEqualTo(1);
        assertThat(count("select count(*) from clinician")).isEqualTo(2);
        assertThat(count("select count(*) from patient")).isEqualTo(12);
        assertThat(count("select count(*) from app_user where role = 'ADMIN'")).isEqualTo(1);
        assertThat(count("select count(*) from family_contact")).isEqualTo(12);
        assertThat(count("select count(*) from family_contact where user_id is not null")).isEqualTo(2);
        assertThat(count("select count(*) from medication")).isEqualTo(36);
        assertThat(count("select count(*) from alert_setting where patient_id is null")).isEqualTo(7);
        assertThat(count("select count(*) from exercise")).isEqualTo(3);
        assertThat(count("select count(*) from alert")).isZero();

        // 6 patients per clinician
        assertThat(jdbc.queryForList("select count(*) from patient group by assigned_clinician_id", Integer.class))
                .containsExactly(6, 6);
        // 14 days of check-ins: 13 past days for everyone, today only once 09:00 Dhaka has passed
        int checkIns = count("select count(*) from check_in");
        assertThat(checkIns).isBetween(12 * 13 - 2 * 3, 12 * 14 - 2 * 3);
        // patients with the "missed" profile have nothing in the last 3 days
        assertThat(count("""
                select count(*) from check_in c join patient p on p.id = c.patient_id
                join app_user u on u.id = p.user_id
                where u.phone in ('+8801700000004', '+8801700000010')
                  and c.checked_in_at > (current_date - 2 + time '00:00') at time zone 'Asia/Dhaka'
                """)).isZero();
        // the emergency profile has exactly one emergency check-in
        assertThat(count("select count(*) from check_in where emergency_flag")).isEqualTo(1);
    }

    @Test
    void thresholdsArePlaceholdersFromTheDocs() {
        Map<String, Object> values = jdbc.queryForMap("""
                select max(value) filter (where key = 'missedCheckinHours') as missed_checkin_hours,
                       max(value) filter (where key = 'systolicMax') as systolic_max,
                       max(value) filter (where key = 'heartRateMin') as heart_rate_min
                from alert_setting""");
        assertThat(values).containsEntry("missed_checkin_hours", 36)
                .containsEntry("systolic_max", 160)
                .containsEntry("heart_rate_min", 50);
    }

    @Test
    void seedIsIdempotent() throws Exception {
        int before = count("select (select count(*) from check_in) + (select count(*) from medication_log) "
                + "+ (select count(*) from app_user)");
        String script = new ClassPathResource("db/seed/R__seed_sample_data.sql").getContentAsString(StandardCharsets.UTF_8);

        // run the whole file again as one implicit transaction, as Flyway would on a checksum change
        jdbc.execute(script);

        int after = count("select (select count(*) from check_in) + (select count(*) from medication_log) "
                + "+ (select count(*) from app_user)");
        assertThat(after).isEqualTo(before);
    }
}
