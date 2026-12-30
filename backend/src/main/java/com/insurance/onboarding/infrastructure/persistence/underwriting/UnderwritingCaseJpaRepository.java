package com.insurance.onboarding.infrastructure.persistence.underwriting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Spring Data repository for underwriting persistence.
 */
public interface UnderwritingCaseJpaRepository
        extends JpaRepository<UnderwritingCaseJpaEntity, UUID> {
}
