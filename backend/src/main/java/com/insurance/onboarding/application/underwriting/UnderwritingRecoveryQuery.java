package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.proposal.ProposalId;

import java.time.Instant;
import java.util.List;

/**
 * Discovers proposals that may require underwriting
 * recovery.
 *
 * Returned candidates are advisory. Their eligibility
 * must be rechecked within a transactional recovery
 * operation before any state is changed.
 */
public interface UnderwritingRecoveryQuery {
    List<ProposalId> findCandidates(
            Instant interruptedAttemptCutoff,
            Instant inactiveProposalCutoff,
            int limit
    );
}