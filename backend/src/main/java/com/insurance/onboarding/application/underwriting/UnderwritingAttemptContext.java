package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.proposal.ProposalDetails;
import com.insurance.onboarding.domain.proposal.ProposalId;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Snapshot of the information required to compute
 * a particular underwriting attempt.
 *
 * Contains no mutable aggregate roots.
 */
public record UnderwritingAttemptContext(
        ProposalId proposalId,
        int attemptNumber,
        ProposalDetails proposalDetails,
        LocalDate assessmentDate,
        Instant attemptStartedAt
) {

    public UnderwritingAttemptContext {

        Objects.requireNonNull(
                proposalId,
                "Proposal ID is required"
        );

        if (attemptNumber <= 0) {
            throw new IllegalArgumentException(
                    "Underwriting attempt number must be positive"
            );
        }

        Objects.requireNonNull(
                proposalDetails,
                "Proposal details are required"
        );

        Objects.requireNonNull(
                assessmentDate,
                "Submission assessment date is required"
        );

        Objects.requireNonNull(
                attemptStartedAt,
                "Attempt start time is required"
        );
    }

    @Override
    public String toString() {
        return "UnderwritingAttemptContext[redacted]";
    }
}