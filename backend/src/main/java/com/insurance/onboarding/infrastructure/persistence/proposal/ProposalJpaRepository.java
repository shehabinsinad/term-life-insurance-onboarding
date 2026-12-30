package com.insurance.onboarding.infrastructure.persistence.proposal;

import com.insurance.onboarding.domain.proposal.ProposalStatus;
import com.insurance.onboarding.domain.proposal.ProposalSummary;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProposalJpaRepository
        extends JpaRepository<ProposalJpaEntity, UUID> {

    @Query("""
        SELECT p.id FROM ProposalJpaEntity p
        WHERE p.applicationReference = :reference AND p.ownerUserId = :ownerUserId
        """)
    Optional<UUID> findOwnedId(String reference, UUID ownerUserId);

    @Query("""
        SELECT p.id FROM ProposalJpaEntity p
        WHERE p.ownerUserId = :ownerUserId AND p.status NOT IN (:terminalStatuses)
        """)
    Optional<UUID> findOpenId(UUID ownerUserId, Collection<ProposalStatus> terminalStatuses);

    @Query("""
        SELECT new com.insurance.onboarding.domain.proposal.ProposalSummary(
            p.applicationReference, p.status, p.createdAt, p.updatedAt, p.coverage.sumAssured)
        FROM ProposalJpaEntity p
        WHERE p.ownerUserId = :ownerUserId
        ORDER BY p.updatedAt DESC, p.id
        """)
    List<ProposalSummary> findSummaries(UUID ownerUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p
        FROM ProposalJpaEntity p
        WHERE p.id = :id
        """)

    Optional<ProposalJpaEntity> findByIdForUpdate(
            @Param("id") UUID id
    );
}
