package com.insurance.onboarding.domain.offer;

import com.insurance.onboarding.domain.proposal.ProposalId;

import java.util.Optional;

/**
 * Persistence contract for the InsuranceOffer aggregate.
 */
public interface InsuranceOfferRepository {

    Optional<InsuranceOffer> findById(InsuranceOfferId id);
    Optional<InsuranceOffer> findByProposalId(ProposalId proposalId);

    InsuranceOffer save(InsuranceOffer offer);
}