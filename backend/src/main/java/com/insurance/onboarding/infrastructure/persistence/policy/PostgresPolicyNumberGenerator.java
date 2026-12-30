package com.insurance.onboarding.infrastructure.persistence.policy;

import com.insurance.onboarding.domain.policy.PolicyNumber;
import com.insurance.onboarding.domain.policy.PolicyNumberGenerator;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Allocates unique policy numbers using a
 * PostgreSQL sequence.
 *
 * Sequence values are not rolled back if the
 * surrounding issuance transaction fails.
 */
@Repository
public class PostgresPolicyNumberGenerator implements PolicyNumberGenerator {

    private static final String NEXT_SEQUENCE_SQL =
            "SELECT nextval('policy_number_seq')";

    private final JdbcTemplate jdbcTemplate;

    public PostgresPolicyNumberGenerator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate);
    }

    /**
     * Allocates a policy number within an existing
     * policy issuance transaction.
     *
     * The year comes from the authoritative
     * business commencement date.
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public PolicyNumber next(
            LocalDate commencementDate
    ) {

        Objects.requireNonNull(
                commencementDate,
                "Commencement date is required"
        );

        int issuanceYear = commencementDate.getYear();

        if (issuanceYear < 1 || issuanceYear > 9999) {
            throw new IllegalArgumentException("Invalid policy issuance year");
        }

        Long sequence = jdbcTemplate.queryForObject(
                NEXT_SEQUENCE_SQL,
                Long.class
        );

        if (sequence == null || sequence <= 0) {
            throw new IllegalStateException(
                    "Unable to allocate policy number"
            );
        }

        return PolicyNumber.of(
                issuanceYear,
                sequence
        );
    }
}