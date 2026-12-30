package com.insurance.onboarding.infrastructure.persistence.history;

import com.insurance.onboarding.domain.history.DecisionEventType;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DecisionHistoryJpaRepository
        extends JpaRepository<DecisionHistoryJpaEntity, Long> {

    List<DecisionHistoryJpaEntity>
    findByProposalIdOrderByOccurredAtAscIdAsc(UUID proposalId);

    Optional<DecisionHistoryJpaEntity>
    findFirstByProposalIdAndEventTypeOrderByOccurredAtDescIdDesc(
            UUID proposalId,
            DecisionEventType eventType
    );
}