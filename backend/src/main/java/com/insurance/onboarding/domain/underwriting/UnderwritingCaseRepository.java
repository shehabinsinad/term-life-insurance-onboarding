package com.insurance.onboarding.domain.underwriting;

import com.insurance.onboarding.domain.proposal.ProposalId;

import java.util.Optional;

/**
 * Persistence contract for underwriting aggregates.
 *
 * Infrastructure-specific persistence details
 * are excluded from the domain layer.
 */
public interface UnderwritingCaseRepository {

    Optional<UnderwritingCase> findByProposalId(ProposalId proposalId);

    /**
     * Persists the aggregate and returns its latest
     * persisted representation, including its version.
     */
    UnderwritingCase save(UnderwritingCase underwritingCase);
}
