package com.yoshin.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.yoshin.support.RepositoryTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Flyway applies every migration and Hibernate's schema validation accepts it (the context would fail otherwise). */
@RepositoryTest
class SchemaMigrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void allVersionedMigrationsApplied() {
        List<String> versions = jdbc.queryForList(
                "select version from flyway_schema_history where success and version is not null order by installed_rank",
                String.class);
        assertThat(versions).containsExactly("1", "2", "3", "4", "5", "6");
    }

    @Test
    void everyTableFromTheDataModelExists() {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'", String.class);
        assertThat(tables).contains(
                "app_user", "refresh_token", "clinic", "clinician", "patient", "family_contact",
                "medication", "medication_schedule", "medication_log", "check_in",
                "exercise", "exercise_plan", "exercise_session",
                "alert_setting", "alert", "alert_recipient", "clinical_note", "follow_up_task");
    }

    @Test
    void syncedTablesHaveSoftDeleteColumn() {
        List<String> synced = jdbc.queryForList(
                "select table_name from information_schema.columns where table_schema = 'public' and column_name = 'deleted_at'",
                String.class);
        assertThat(synced).containsExactlyInAnyOrder(
                "patient", "medication", "medication_schedule", "medication_log", "check_in",
                "exercise_plan", "exercise_session", "alert");
    }

    @Test
    void foreignKeysAreIndexed() {
        // every FK column must lead some index (scale-ready rule in CLAUDE.md)
        List<String> unindexed = jdbc.queryForList("""
                select c.conrelid::regclass || '.' || a.attname
                from pg_constraint c
                join pg_attribute a on a.attrelid = c.conrelid and a.attnum = c.conkey[1]
                where c.contype = 'f'
                  and not exists (
                      select 1 from pg_index i
                      where i.indrelid = c.conrelid and i.indkey[0] = c.conkey[1])
                """, String.class);
        assertThat(unindexed).isEmpty();
    }
}
