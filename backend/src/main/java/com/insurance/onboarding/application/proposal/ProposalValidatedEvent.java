package com.insurance.onboarding.application.proposal;

import com.insurance.onboarding.domain.proposal.ProposalId;

import java.util.Objects;

/**
 * Indicates that a proposal has passed submission
 * validation and is eligible for underwriting.
 *
 * Contains only the internal proposal identifier.
 */
public record ProposalValidatedEvent(
        ProposalId proposalId
) {

    public ProposalValidatedEvent {
        Objects.requireNonNull(
                proposalId,
                "Proposal ID is required"
        );
    }
}