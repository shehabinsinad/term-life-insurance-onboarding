package com.insurance.onboarding.integration.support;

import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

import java.sql.SQLException;
import java.util.Objects;

/**
 * Centralizes database cleanup for PostgreSQL
 * integration tests.
 *
 * Must never be used against a non-test database.
 */
public final class TestDatabaseCleaner {

    private static final String TEST_DATABASE =
            "term_life_onboarding_test";

    private TestDatabaseCleaner() {
    }

    public static void clean(
            DataSource dataSource,
            JdbcTemplate jdbcTemplate
    ) throws SQLException {

        Objects.requireNonNull(dataSource);
        Objects.requireNonNull(jdbcTemplate);

        // Verify the actual datasource used for deletion.
        if (jdbcTemplate.getDataSource() != dataSource) {

            throw new IllegalStateException(
                    "Test cleanup datasource mismatch"
            );
        }

        try (var connection = dataSource.getConnection()) {

            if (!TEST_DATABASE.equals(
                    connection.getCatalog()
            )) {

                throw new IllegalStateException(
                        "Refusing to clear a non-test database"
                );
            }
        }

        jdbcTemplate.update("DELETE FROM policies");

        // Delete children before their parent proposals.
        jdbcTemplate.update(
                "DELETE FROM insurance_offers"
        );

        jdbcTemplate.update(
                "DELETE FROM underwriting_cases"
        );

        jdbcTemplate.update(
                "DELETE FROM decision_history"
        );

        jdbcTemplate.update(
                "DELETE FROM proposals"
        );
        jdbcTemplate.update("DELETE FROM app_users");
    }
}