package com.insurance.onboarding.infrastructure.persistence.underwriting;

import com.insurance.onboarding.application.underwriting.UnderwritingRecoveryQuery;

import com.insurance.onboarding.domain.proposal.ProposalId;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * PostgreSQL query adapter for discovering underwriting
 * recovery candidates without loading entire aggregates.
 */
@Repository
public class JdbcUnderwritingRecoveryQuery implements UnderwritingRecoveryQuery {

    private final JdbcTemplate jdbcTemplate;

    public JdbcUnderwritingRecoveryQuery(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProposalId> findCandidates(

            Instant interruptedAttemptCutoff,
            Instant inactiveProposalCutoff,
            int limit

    ) {

        Objects.requireNonNull(interruptedAttemptCutoff);
        Objects.requireNonNull(inactiveProposalCutoff);

        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException(
                    "Recovery query limit must be between 1 and 100"
            );
        }

        return jdbcTemplate.query(
                """
                SELECT p.id
                FROM proposals p

                LEFT JOIN underwriting_cases uc
                    ON uc.proposal_id = p.id

                WHERE

                    (
                        p.status = 'VALIDATED'
                        AND uc.proposal_id IS NULL
                        AND p.updated_at <= ?
                    )

                    OR

                    (
                        p.status = 'UNDER_UNDERWRITING'

                        AND uc.proposal_id IS NOT NULL
                        AND uc.assessment IS NULL

                        AND
                        (
                            (
                                uc.attempt_started_at IS NOT NULL
                                AND uc.attempt_started_at <= ?
                            )

                            OR

                            (
                                uc.attempt_started_at IS NULL
                                AND uc.updated_at <= ?
                            )
                        )
                    )

                ORDER BY

                    -- Repair abandoned claims even when the executor has an unclaimed backlog.
                    (uc.proposal_id IS NULL),

                    CASE
                        WHEN uc.attempt_started_at IS NOT NULL
                            THEN uc.attempt_started_at

                        WHEN uc.proposal_id IS NOT NULL
                            THEN uc.updated_at

                        ELSE p.updated_at
                    END,

                    p.id

                LIMIT ?
                """,

                (resultSet, rowNumber) ->
                        new ProposalId(
                                resultSet.getObject(
                                        "id",
                                        UUID.class
                                )
                        ),

                Timestamp.from(inactiveProposalCutoff),
                Timestamp.from(interruptedAttemptCutoff),
                Timestamp.from(inactiveProposalCutoff),
                limit
        );
    }
}
