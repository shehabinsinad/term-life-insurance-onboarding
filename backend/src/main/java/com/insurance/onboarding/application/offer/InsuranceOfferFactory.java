package com.insurance.onboarding.application.offer;

import com.insurance.onboarding.domain.offer.InsuranceOffer;
import com.insurance.onboarding.domain.offer.InsuranceOfferId;

import com.insurance.onboarding.domain.pricing.PremiumBreakdown;
import com.insurance.onboarding.domain.pricing.PremiumCalculator;
import com.insurance.onboarding.domain.pricing.PricingInput;

import com.insurance.onboarding.domain.proposal.ProposalDetails;
import com.insurance.onboarding.domain.proposal.ProposalId;

import com.insurance.onboarding.domain.underwriting.UnderwritingAssessment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Prepares an insurance offer from validated proposal
 * details and an eligible underwriting assessment.
 *
 * Does not persist aggregates or modify proposal state.
 */
public final class InsuranceOfferFactory {

    private static final Logger log = LoggerFactory.getLogger(InsuranceOfferFactory.class);

    private final PricingInputMapper pricingInputMapper;

    private final PremiumCalculator premiumCalculator;

    public InsuranceOfferFactory(
            PricingInputMapper pricingInputMapper,
            PremiumCalculator premiumCalculator
    ) {

        this.pricingInputMapper =
                Objects.requireNonNull(pricingInputMapper);

        this.premiumCalculator =
                Objects.requireNonNull(premiumCalculator);
    }

    public InsuranceOffer create(
            ProposalId proposalId,
            ProposalDetails details,
            LocalDate assessmentDate,
            UnderwritingAssessment assessment,
            Instant offerCreatedAt
    ) {

        Objects.requireNonNull(proposalId);
        Objects.requireNonNull(details);
        Objects.requireNonNull(assessmentDate);
        Objects.requireNonNull(assessment);
        Objects.requireNonNull(offerCreatedAt);

        if (!assessment.isOfferEligible()) {

            throw new IllegalArgumentException(
                    "Underwriting assessment does not permit an offer"
            );
        }

        if (offerCreatedAt.isBefore(assessment.assessedAt())) {

            throw new IllegalArgumentException(
                    "Offer cannot precede underwriting assessment"
            );
        }

        PricingInput pricingInput =
                pricingInputMapper.map(
                        details,
                        assessmentDate
                );

        PremiumBreakdown premium =
                premiumCalculator.calculate(
                        pricingInput,
                        assessment
                );

        if (log.isDebugEnabled()) {
            var schedule = premium.paymentSchedule();
            log.debug("Premium factors: base rate {} per 1,000; age {}; term {}; smoker {}.",
                    premium.baseRatePerThousand(), premium.ageFactor(), premium.termFactor(), premium.smokerFactor());
            log.debug("Offer pricing: standard annual {}; loading amount {}; final annual {}; "
                            + "payment frequency {} ({} per year); regular installment {}; final installment {} "
                            + "(proposal {}).",
                    premium.standardAnnualPremium().amount().toPlainString(),
                    premium.loadingAmount().amount().toPlainString(), premium.annualPremium().amount().toPlainString(),
                    schedule.frequency(), schedule.installmentCount(), schedule.regularInstallment().amount().toPlainString(),
                    schedule.finalInstallment().amount().toPlainString(), proposalId.value());
        }
        return InsuranceOffer.create(
                InsuranceOfferId.generate(),
                proposalId,
                assessment,
                premium,
                offerCreatedAt
        );
    }
}
