package com.insurance.onboarding.domain.proposal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProposalRepository {

    void insert(Proposal proposal, UUID ownerUserId, String reference);
    void save(Proposal proposal);

    Optional<ProposalId> findOwnedId(String reference, UUID ownerUserId);
    Optional<ProposalId> findOpenId(UUID ownerUserId);
    List<ProposalSummary> findSummaries(UUID ownerUserId);

    /**
     * Loads a proposal while acquiring an exclusive row lock.
     *
     * Must be invoked inside an active transaction.
     */
    Optional<Proposal> findByIdForUpdate(ProposalId id);
    Optional<Proposal> findById(ProposalId id);
}
