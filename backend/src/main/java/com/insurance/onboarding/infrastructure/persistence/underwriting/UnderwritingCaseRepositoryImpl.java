package com.insurance.onboarding.infrastructure.persistence.underwriting;

import com.insurance.onboarding.domain.proposal.ProposalId;
import com.insurance.onboarding.domain.underwriting.UnderwritingCase;
import com.insurance.onboarding.domain.underwriting.UnderwritingCaseRepository;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

/**
 * PostgreSQL persistence adapter for underwriting cases.
 *
 * Preserves the originally loaded aggregate version
 * so Hibernate can detect stale concurrent updates.
 */
@Repository
public class UnderwritingCaseRepositoryImpl
        implements UnderwritingCaseRepository {

    private final UnderwritingCaseJpaRepository jpaRepository;
    private final UnderwritingCaseMapper mapper;

    public UnderwritingCaseRepositoryImpl(
            UnderwritingCaseJpaRepository jpaRepository,
            UnderwritingCaseMapper mapper
    ) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UnderwritingCase> findByProposalId(ProposalId proposalId) {

        Objects.requireNonNull(
                proposalId,
                "Proposal ID is required"
        );

        return jpaRepository.findById(proposalId.value())
                .map(mapper::toDomain);
    }

    @Override
    @Transactional
    public UnderwritingCase save(
            UnderwritingCase underwritingCase
    ) {

        Objects.requireNonNull(
                underwritingCase,
                "Underwriting case is required"
        );

        /*
         * Map the original aggregate version rather than
         * loading the newest version and overwriting it
         * with potentially stale domain state.
         */
        UnderwritingCaseJpaEntity entity = mapper.toJpaEntity(underwritingCase);

        /*
         * Flush before returning so Hibernate assigns
         * the persisted version and detects database
         * constraint or optimistic-lock conflicts.
         */
        UnderwritingCaseJpaEntity persisted = jpaRepository.saveAndFlush(entity);
        return mapper.toDomain(persisted);
    }
}
