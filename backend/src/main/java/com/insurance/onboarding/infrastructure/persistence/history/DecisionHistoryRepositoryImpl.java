package com.insurance.onboarding.infrastructure.persistence.history;

import com.insurance.onboarding.domain.history.DecisionEventType;
import com.insurance.onboarding.domain.history.DecisionHistoryEntry;
import com.insurance.onboarding.domain.history.DecisionHistoryRepository;
import com.insurance.onboarding.domain.proposal.ProposalId;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class DecisionHistoryRepositoryImpl
        implements DecisionHistoryRepository {

    private final DecisionHistoryJpaRepository jpaRepository;

    public DecisionHistoryRepositoryImpl(
            DecisionHistoryJpaRepository jpaRepository
    ) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public void append(DecisionHistoryEntry entry) {

        DecisionHistoryJpaEntity entity = new DecisionHistoryJpaEntity(
                entry.proposalId().value(),
                entry.eventType(),
                entry.details(),
                entry.occurredAt()
        );

        jpaRepository.save(entity);
    }

    @Override
    public List<DecisionHistoryEntry> findByProposalId(
            ProposalId proposalId
    ) {

        return jpaRepository
                .findByProposalIdOrderByOccurredAtAscIdAsc(proposalId.value())
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<DecisionHistoryEntry> findLatest(
            ProposalId proposalId,
            DecisionEventType eventType
    ) {

        return jpaRepository
                .findFirstByProposalIdAndEventTypeOrderByOccurredAtDescIdDesc(
                        proposalId.value(),
                        eventType
                )
                .map(this::toDomain);
    }

    private DecisionHistoryEntry toDomain(
            DecisionHistoryJpaEntity entity
    ) {

        return new DecisionHistoryEntry(new ProposalId(entity.getProposalId()),
                entity.getEventType(),
                entity.getDetails(),
                entity.getOccurredAt()
        );
    }
}