package com.insurance.onboarding.infrastructure.persistence.policy;

import com.insurance.onboarding.domain.policy.PolicySummary;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read operations for immutable issued policies.
 *
 * Insert operations are handled explicitly by
 * PolicyRepositoryImpl.
 */
public interface PolicyJpaRepository
        extends Repository<PolicyJpaEntity, UUID> {

    Optional<PolicyJpaEntity> findById(UUID id);
    Optional<PolicyJpaEntity> findByProposalId(UUID proposalId);
    Optional<PolicyJpaEntity> findByOfferId(UUID offerId);

    // Project only card fields from the issued snapshot, never the applicant's current form.
    @Query(value = """
            SELECT p.policy_number, CAST(p.terms ->> 'sumAssured' AS numeric),
                   p.policy_term, CAST(p.terms ->> 'annualPremium' AS numeric),
                   p.terms ->> 'paymentFrequency', p.commencement_date
            FROM policies p JOIN proposals a ON a.id = p.proposal_id
            WHERE a.owner_user_id = :ownerUserId
            ORDER BY p.issued_at DESC, p.policy_number DESC
            """, nativeQuery = true)
    List<PolicySummary> findOwnedSummaries(UUID ownerUserId);

    @Query("""
            SELECT p FROM PolicyJpaEntity p JOIN ProposalJpaEntity a ON a.id = p.proposalId
            WHERE a.ownerUserId = :ownerUserId AND p.policyNumber = :number
            """)
    Optional<PolicyJpaEntity> findOwnedByNumber(UUID ownerUserId, String number);
}
