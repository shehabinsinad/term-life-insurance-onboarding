package com.insurance.onboarding.infrastructure.persistence.proposal;

import com.insurance.onboarding.domain.proposal.*;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.Optional;

@Repository
public class ProposalRepositoryImpl
        implements ProposalRepository {

    private final ProposalJpaRepository jpaRepository;

    private final EntityManager entityManager;

    public ProposalRepositoryImpl(
            ProposalJpaRepository jpaRepository,
            EntityManager entityManager
    ) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public void insert(Proposal proposal, UUID ownerUserId, String reference) {
        jpaRepository.saveAndFlush(ProposalMapper.toJpaEntity(proposal, ownerUserId, reference));
    }

    @Override
    public Optional<ProposalId> findOwnedId(String reference, UUID ownerUserId) {
        return jpaRepository.findOwnedId(reference, ownerUserId).map(ProposalId::new);
    }

    @Override
    public Optional<ProposalId> findOpenId(UUID ownerUserId) {
        var terminalStatuses = Arrays.stream(ProposalStatus.values()).filter(ProposalStatus::isTerminal).toList();
        return jpaRepository.findOpenId(ownerUserId, terminalStatuses).map(ProposalId::new);
    }

    @Override
    public List<ProposalSummary> findSummaries(UUID ownerUserId) {
        return jpaRepository.findSummaries(ownerUserId);
    }

    @Override
    public void save(Proposal proposal) {

        ProposalJpaEntity entity = jpaRepository
                .findById(proposal.getId().value())
                .map(existing -> {

                    ProposalMapper.updateJpaEntity(
                            existing,
                            proposal
                    );

                    return existing;
                })
                .orElseThrow(() -> new IllegalStateException("Cannot update an unsaved proposal."));

        // Flush before dependent writes, including releasing an expired draft's open slot.
        jpaRepository.saveAndFlush(entity);
    }

    @Override
    public Optional<Proposal> findById(ProposalId id) {

        return jpaRepository.findById(id.value())
                .map(ProposalMapper::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Proposal> findByIdForUpdate(
            ProposalId id
    ) {

        return jpaRepository.findByIdForUpdate(id.value())
                .map(entity -> {

                    // Refresh the locked entity to ensure lifecycle
                    // decisions use the latest persisted state.
                    entityManager.refresh(
                            entity,
                            LockModeType.PESSIMISTIC_WRITE
                    );

                    return ProposalMapper.toDomain(entity);
                });
    }
}
