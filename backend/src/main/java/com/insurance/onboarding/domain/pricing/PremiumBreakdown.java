package com.insurance.onboarding.domain.pricing;

import com.insurance.onboarding.domain.shared.Money;
import com.insurance.onboarding.domain.underwriting.PremiumLoading;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Immutable breakdown of a calculated term life premium.
 *
 * Retains the factors and amounts used to produce
 * the final premium for offer generation.
 */
public record PremiumBreakdown(

        PricingInput input,
        BigDecimal baseRatePerThousand,
        BigDecimal ageFactor,
        BigDecimal termFactor,
        BigDecimal smokerFactor,
        PremiumLoading loading,
        Money baseAnnualPremium,
        Money standardAnnualPremium,
        Money loadingAmount,
        Money annualPremium,
        PaymentSchedule paymentSchedule,
        String pricingVersion

) {

    public PremiumBreakdown {

        Objects.requireNonNull(input);
        Objects.requireNonNull(baseRatePerThousand);
        Objects.requireNonNull(ageFactor);
        Objects.requireNonNull(termFactor);
        Objects.requireNonNull(smokerFactor);
        Objects.requireNonNull(loading);

        Objects.requireNonNull(baseAnnualPremium);
        Objects.requireNonNull(standardAnnualPremium);
        Objects.requireNonNull(loadingAmount);
        Objects.requireNonNull(annualPremium);
        Objects.requireNonNull(paymentSchedule);

        if (pricingVersion == null || pricingVersion.isBlank()) {

            throw new IllegalArgumentException(
                    "Pricing version is required."
            );
        }

        if (baseRatePerThousand.signum() <= 0
                || ageFactor.signum() <= 0
                || termFactor.signum() <= 0
                || smokerFactor.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Pricing factors must be positive."
            );
        }

        if (annualPremium.amount().signum() <= 0) {
            throw new IllegalArgumentException(
                    "Annual premium must be positive."
            );
        }

        Money expectedAnnual = standardAnnualPremium.add(loadingAmount);

        if (!expectedAnnual.equals(annualPremium)) {
            throw new IllegalArgumentException(
                    "Premium breakdown amounts do not reconcile."
            );
        }

        if (paymentSchedule.frequency() != input.paymentFrequency()) {
            throw new IllegalArgumentException(
                    "Payment frequency is inconsistent."
            );
        }

        if (!paymentSchedule.annualTotal().equals(annualPremium)) {
            throw new IllegalArgumentException(
                    "Installments do not reconcile with annual premium."
            );
        }
    }
}