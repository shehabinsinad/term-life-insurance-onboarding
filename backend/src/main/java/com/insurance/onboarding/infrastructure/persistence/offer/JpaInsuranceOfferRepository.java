package com.insurance.onboarding.infrastructure.persistence.offer;

import com.insurance.onboarding.domain.offer.*;
import com.insurance.onboarding.domain.pricing.PremiumBreakdown;
import com.insurance.onboarding.domain.proposal.ProposalId;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/**
 * PostgreSQL persistence adapter for the InsuranceOffer
 * aggregate.
 *
 * Existing offers permit lifecycle updates only.
 * Commercial terms remain immutable after insertion.
 */
@Repository
public class JpaInsuranceOfferRepository implements InsuranceOfferRepository {

    private final SpringDataInsuranceOfferRepository jpaRepository;
    private final InsuranceOfferPersistenceMapper mapper;

    public JpaInsuranceOfferRepository(
            SpringDataInsuranceOfferRepository jpaRepository,
            InsuranceOfferPersistenceMapper mapper
    ) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InsuranceOffer> findById(
            InsuranceOfferId id
    ) {

        Objects.requireNonNull(
                id,
                "Insurance offer ID is required"
        );

        return jpaRepository.findById(id.value())
                .map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InsuranceOffer> findByProposalId(ProposalId proposalId) {

        Objects.requireNonNull(
                proposalId,
                "Proposal ID is required"
        );

        return jpaRepository
                .findByProposalId(proposalId.value())
                .map(mapper::toDomain);
    }

    @Override
    @Transactional
    public InsuranceOffer save(InsuranceOffer offer) {

        Objects.requireNonNull(
                offer,
                "Insurance offer is required"
        );

        if (offer.version() == null) {
            return insertNewOffer(offer);
        }

        return updateExistingOffer(offer);
    }

    private InsuranceOffer insertNewOffer(InsuranceOffer offer) {

        if (!offer.isOpen()) {
            throw new InvalidInsuranceOfferOperationException(
                    "A new insurance offer must be open"
            );
        }

        InsuranceOfferJpaEntity entity = mapper.toEntity(offer);
        InsuranceOfferJpaEntity saved = jpaRepository.saveAndFlush(entity);

        return mapper.toDomain(saved);
    }

    private InsuranceOffer updateExistingOffer(InsuranceOffer offer) {

        InsuranceOfferJpaEntity existingEntity = jpaRepository.findById(
                offer.id().value())
                .orElseThrow(() -> staleOffer(offer));

        if (!Objects.equals(
                existingEntity.getVersion(),
                offer.version()
        )) {
            throw staleOffer(offer);
        }

        InsuranceOffer persistedOffer = mapper.toDomain(existingEntity);

        validateImmutableFields(
                persistedOffer,
                offer
        );

        validateLifecycleUpdate(
                persistedOffer,
                offer
        );

        existingEntity.updateLifecycle(offer);
        InsuranceOfferJpaEntity saved = jpaRepository.saveAndFlush(existingEntity);

        return mapper.toDomain(saved);
    }

    private void validateImmutableFields(
            InsuranceOffer persisted,
            InsuranceOffer incoming
    ) {

        if (!persisted.proposalId().equals(incoming.proposalId())) {
            throw new IllegalArgumentException(
                    "Insurance offer proposal cannot be changed"
            );
        }

        if (!persisted.createdAt().equals(
                incoming.createdAt().truncatedTo(ChronoUnit.MICROS)
        )) {

            throw new IllegalArgumentException(
                    "Insurance offer creation time cannot be changed"
            );
        }

        if (!sameTerms(
                persisted.terms(),
                incoming.terms()
        )) {

            throw new IllegalArgumentException(
                    "Insurance offer commercial terms cannot be changed"
            );
        }
    }

    /**
     * Compare monetary and pricing values numerically.
     * BigDecimal scale differences caused by JSON serialization
     * do not represent a change in commercial terms.
     */
    private boolean sameTerms(
            InsuranceOfferTerms first,
            InsuranceOfferTerms second
    ) {

        if (!first.exclusions().equals(second.exclusions())) {
            return false;
        }

        if (!first.underwritingPolicyVersion().equals(
                second.underwritingPolicyVersion()
        )) {
            return false;
        }

        PremiumBreakdown a = first.premiumBreakdown();
        PremiumBreakdown b = second.premiumBreakdown();

        return a.input().equals(b.input())
                && a.baseRatePerThousand()
                .compareTo(
                        b.baseRatePerThousand()
                ) == 0

                && a.ageFactor()
                .compareTo(b.ageFactor()) == 0

                && a.termFactor()
                .compareTo(b.termFactor()) == 0

                && a.smokerFactor()
                .compareTo(b.smokerFactor()) == 0

                && a.loading().equals(b.loading())

                && a.baseAnnualPremium().amount()
                .compareTo(
                        b.baseAnnualPremium().amount()
                ) == 0

                && a.standardAnnualPremium().amount()
                .compareTo(
                        b.standardAnnualPremium().amount()
                ) == 0

                && a.loadingAmount().amount()
                .compareTo(
                        b.loadingAmount().amount()
                ) == 0

                && a.annualPremium().amount()
                .compareTo(
                        b.annualPremium().amount()
                ) == 0

                && a.paymentSchedule().frequency()
                == b.paymentSchedule().frequency()

                && a.paymentSchedule()
                .regularInstallment().amount()
                .compareTo(
                        b.paymentSchedule()
                                .regularInstallment().amount()
                ) == 0

                && a.paymentSchedule()
                .finalInstallment().amount()
                .compareTo(
                        b.paymentSchedule()
                                .finalInstallment().amount()
                ) == 0

                && a.pricingVersion().equals(
                b.pricingVersion()
        );
    }

    private void validateLifecycleUpdate(
            InsuranceOffer persisted,
            InsuranceOffer incoming
    ) {

        var incomingUpdatedAt =
                incoming.updatedAt()
                        .truncatedTo(ChronoUnit.MICROS);

        var incomingRespondedAt =
                incoming.respondedAt() == null
                        ? null
                        : incoming.respondedAt()
                        .truncatedTo(ChronoUnit.MICROS);

        if (persisted.status() == incoming.status()) {

            if (!persisted.updatedAt().equals(
                    incomingUpdatedAt
            ) || !Objects.equals(
                    persisted.respondedAt(),
                    incomingRespondedAt
            )) {

                throw new InvalidInsuranceOfferOperationException(
                        "Offer timestamps cannot change without a lifecycle transition"
                );
            }

            // Saving unchanged state is permitted.
            return;
        }

        if (!persisted.isOpen()) {

            throw new InvalidInsuranceOfferOperationException(
                    "A terminal insurance offer cannot change status"
            );
        }

        if (!incoming.status().isTerminal()) {

            throw new InvalidInsuranceOfferOperationException(
                    "Invalid insurance offer lifecycle transition"
            );
        }

        if (incomingUpdatedAt.isBefore(
                persisted.updatedAt()
        )) {

            throw new InvalidInsuranceOfferOperationException(
                    "Insurance offer update time cannot move backwards"
            );
        }
    }

    private ObjectOptimisticLockingFailureException staleOffer(
            InsuranceOffer offer
    ) {

        return new ObjectOptimisticLockingFailureException(
                InsuranceOfferJpaEntity.class,
                offer.id().value()
        );
    }
}