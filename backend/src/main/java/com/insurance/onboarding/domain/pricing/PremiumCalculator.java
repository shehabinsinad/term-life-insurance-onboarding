package com.insurance.onboarding.domain.pricing;

import com.insurance.onboarding.domain.shared.Money;

import com.insurance.onboarding.domain.underwriting
        .UnderwritingAssessment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Pure domain service responsible for calculating
 * term life insurance premiums.
 *
 * Only offer-eligible underwriting assessments
 * may receive an automatic premium.
 */
public final class PremiumCalculator {

    private static final int CURRENCY_SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    public PremiumBreakdown calculate(
            PricingInput input,
            UnderwritingAssessment assessment
    ) {

        Objects.requireNonNull(
                input,
                "Pricing input is required"
        );

        Objects.requireNonNull(
                assessment,
                "Underwriting assessment is required"
        );

        if (!assessment.isOfferEligible()) {
            throw new IllegalArgumentException(
                    "Referred applications are not eligible "
                            + "for automatic premium calculation."
            );
        }

        BigDecimal baseRate =
                TermLifePricingRules.BASE_RATE_PER_THOUSAND;

        BigDecimal ageFactor =
                TermLifePricingRules.ageFactor(
                        input.entryAge()
                );

        BigDecimal termFactor =
                TermLifePricingRules.termFactor(
                        input.policyTerm()
                );

        BigDecimal smokerFactor =
                TermLifePricingRules.smokerFactor(
                        input.smoker()
                );

        BigDecimal loadingFactor =
                TermLifePricingRules.loadingFactor(
                        assessment.loading()
                );

        /*
         * Preserve exact intermediate values.
         * Round only monetary amounts exposed
         * in the final pricing breakdown.
         */
        BigDecimal rawBase =
                input.sumAssured()
                        .value()
                        .amount()
                        .movePointLeft(3)
                        .multiply(baseRate);

        BigDecimal rawStandard = rawBase
                .multiply(ageFactor)
                .multiply(termFactor)
                .multiply(smokerFactor);

        BigDecimal rawAnnual = rawStandard.multiply(loadingFactor);
        Money basePremium = roundedMoney(rawBase);
        Money standardPremium = roundedMoney(rawStandard);
        Money annualPremium = roundedMoney(rawAnnual);

        /*
         * Derive the displayed loading amount
         * from rounded totals to ensure that
         * the premium breakdown reconciles.
         */
        Money loadingAmount = new Money(
                annualPremium.amount().subtract(
                        standardPremium.amount()
                )
        );

        PaymentSchedule schedule =
                PaymentSchedule.from(
                        annualPremium,
                        input.paymentFrequency()
                );

        return new PremiumBreakdown(
                input,
                baseRate,
                ageFactor,
                termFactor,
                smokerFactor,
                assessment.loading(),
                basePremium,
                standardPremium,
                loadingAmount,
                annualPremium,
                schedule,
                TermLifePricingRules.PRICING_VERSION
        );
    }

    private Money roundedMoney(BigDecimal amount) {

        return new Money(amount.setScale(
                        CURRENCY_SCALE,
                        ROUNDING
                )
        );
    }
}