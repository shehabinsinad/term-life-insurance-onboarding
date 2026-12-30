package com.insurance.onboarding.domain.policy;

import com.insurance.onboarding.domain.offer.InsuranceOfferId;
import com.insurance.onboarding.domain.proposal.ProposalId;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence abstraction for issued policies.
 *
 * Policies are immutable within the current
 * onboarding scope.
 */
public interface PolicyRepository {

    Optional<Policy> findById(PolicyId id);
    Optional<Policy> findByProposalId(ProposalId proposalId);
    Optional<Policy> findByOfferId(InsuranceOfferId offerId);
    List<PolicySummary> findOwnedSummaries(UUID ownerUserId);
    Optional<Policy> findOwnedByNumber(UUID ownerUserId, PolicyNumber number);

    Policy save(Policy policy);
}
