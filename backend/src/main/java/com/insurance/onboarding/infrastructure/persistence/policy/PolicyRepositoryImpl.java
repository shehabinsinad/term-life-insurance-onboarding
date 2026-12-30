package com.insurance.onboarding.infrastructure.persistence.policy;

import com.insurance.onboarding.domain.offer.InsuranceOfferId;

import com.insurance.onboarding.domain.policy.Policy;
import com.insurance.onboarding.domain.policy.PolicyId;
import com.insurance.onboarding.domain.policy.PolicyNumber;
import com.insurance.onboarding.domain.policy.PolicyRepository;
import com.insurance.onboarding.domain.policy.PolicySummary;

import com.insurance.onboarding.domain.proposal.ProposalId;

import jakarta.persistence.EntityManager;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Insert-only persistence adapter for issued policies.
 *
 * Original policyholder and contractual snapshots
 * must never be overwritten through this repository.
 */
@Repository
public class PolicyRepositoryImpl implements PolicyRepository {

    private final PolicyJpaRepository jpaRepository;
    private final PolicyPersistenceMapper mapper;
    private final EntityManager entityManager;

    public PolicyRepositoryImpl(
            PolicyJpaRepository jpaRepository,
            PolicyPersistenceMapper mapper,
            EntityManager entityManager
    ) {
        this.jpaRepository = Objects.requireNonNull(jpaRepository);
        this.mapper = Objects.requireNonNull(mapper);
        this.entityManager = Objects.requireNonNull(entityManager);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Policy> findById(PolicyId id) {

        Objects.requireNonNull(id);

        return jpaRepository.findById(id.value()
        ).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Policy> findByProposalId(ProposalId proposalId) {

        Objects.requireNonNull(proposalId);

        return jpaRepository.findByProposalId(proposalId.value()
        ).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Policy> findByOfferId(InsuranceOfferId offerId) {

        Objects.requireNonNull(offerId);

        return jpaRepository.findByOfferId(offerId.value()
        ).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PolicySummary> findOwnedSummaries(UUID ownerUserId) {
        return jpaRepository.findOwnedSummaries(ownerUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Policy> findOwnedByNumber(UUID ownerUserId, PolicyNumber number) {
        return jpaRepository.findOwnedByNumber(ownerUserId, number.value()).map(mapper::toDomain);
    }

    /**
     * Inserts a newly issued policy within the
     * existing issuance transaction.
     *
     * Duplicate identifiers are rejected by JPA
     * or PostgreSQL uniqueness constraints.
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Policy save(Policy policy) {

        Objects.requireNonNull(policy);
        PolicyJpaEntity entity = mapper.toEntity(policy);

        /*
         * Use persist rather than merge.
         *
         * An existing policy must not be updated.
         */
        entityManager.persist(entity);

        /*
         * Surface database constraint violations
         * before the issuance workflow completes.
         */
        entityManager.flush();

        return mapper.toDomain(entity);
    }
}
