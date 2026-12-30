package com.insurance.onboarding.infrastructure.persistence.offer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data access to the insurance offer persistence model.
 */
public interface SpringDataInsuranceOfferRepository
        extends JpaRepository<InsuranceOfferJpaEntity, UUID> {

    Optional<InsuranceOfferJpaEntity> findByProposalId(
            UUID proposalId
    );
}