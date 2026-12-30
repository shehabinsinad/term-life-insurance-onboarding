package com.insurance.onboarding.application.proposal;

import com.insurance.onboarding.domain.proposal.ProposalStatus;
import java.time.Instant;

public record CreateDraftResult(
        String applicationReference,
        ProposalStatus status,
        Instant createdAt
) {
    // Prevent accidental credential exposure through logging.
    @Override
    public String toString() {
        return "CreateDraftResult[status=" + status
                + ", createdAt=" + createdAt + "]";
    }
}