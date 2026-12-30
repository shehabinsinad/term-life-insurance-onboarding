package com.insurance.onboarding.domain.history;

import com.insurance.onboarding.domain.proposal.ProposalId;

import java.util.List;
import java.util.Optional;

public interface DecisionHistoryRepository {

    /**
     * Appends a new historical fact.
     */
    void append(DecisionHistoryEntry entry);

    /**
     * Retrieves history in chronological event order.
     */
    List<DecisionHistoryEntry> findByProposalId(ProposalId proposalId);

    /**
     * Retrieves the latest occurrence of a particular event.
     */
    Optional<DecisionHistoryEntry> findLatest(
            ProposalId proposalId,
            DecisionEventType eventType
    );
}