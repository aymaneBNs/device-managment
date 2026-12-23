package com.example.deviceapi.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.deviceapi.support.IntegrationTest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Flyway and the entities must agree. The context itself proves half of it: it only starts because
 * {@code ddl-auto=validate} found every mapped column in the migrated schema. This class checks the rest,
 * including the rules that must hold even for writers that bypass the Java code.
 */
@IntegrationTest
class DeviceSchemaTests {

    private static final String INSERT =
            "insert into devices (id, name, brand, state, creation_time) values (?, ?, ?, ?, now())";

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanTable() {
        jdbc.update("delete from devices");
    }

    @Test
    void bothMigrationsAreAppliedInOrder() {
        List<String> versions = jdbc.queryForList(
                "select version from flyway_schema_history where success order by installed_rank", String.class);

        assertThat(versions).containsExactly("1", "2");
    }

    @Test
    void theSchemaHasTheVersionColumnWithADefault() {
        jdbc.update(INSERT, UUID.randomUUID(), "Pixel", "Google", "AVAILABLE");

        Long version = jdbc.queryForObject("select version from devices", Long.class);

        assertThat(version).isZero();
    }

    @ParameterizedTest
    @CsvSource(value = {"'', Google, AVAILABLE", "'   ', Google, AVAILABLE", "Pixel, '', AVAILABLE",
            "Pixel, '  ', AVAILABLE", "Pixel, Google, BROKEN", "Pixel, Google, available"})
    void theDatabaseRejectsValuesTheApiWouldNeverAccept(String name, String brand, String state) {
        assertThatThrownBy(() -> jdbc.update(INSERT, UUID.randomUUID(), name, brand, state))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theDatabaseRejectsAMissingCreationTime() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into devices (id, name, brand, state) values (?, 'Pixel', 'Google', 'AVAILABLE')",
                UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theDatabaseRejectsAValueLongerThanTheColumn() {
        assertThatThrownBy(() -> jdbc.update(INSERT, UUID.randomUUID(), "x".repeat(256), "Google", "AVAILABLE"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theFilterIndexesExist() {
        List<String> indexes = jdbc.queryForList(
                "select indexname from pg_indexes where tablename = 'devices'", String.class);

        assertThat(indexes).contains("idx_devices_brand", "idx_devices_state");
    }
}
