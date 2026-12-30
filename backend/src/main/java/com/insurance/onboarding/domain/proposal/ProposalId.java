package com.insurance.onboarding.domain.proposal;

import java.util.Objects;
import java.util.UUID;

/**
 * ProposalId is a value object, while the Proposal identified by it is an entity.
 */
public record ProposalId(UUID value) {

    public ProposalId {
        Objects.requireNonNull(value, "Proposal ID cannot be null");
    }

    public static ProposalId generate() {
        return new ProposalId(UUID.randomUUID());
    }
}