package com.insurance.onboarding.domain.pricing;

import com.insurance.onboarding.domain.shared.Age;
import com.insurance.onboarding.domain.underwriting.PremiumLoading;

import java.math.BigDecimal;
import java.util.Objects;

import static com.insurance.onboarding.domain.proposal.validation
        .TermLifeEligibilityRules.*;

/**
 * Defines the illustrative pricing factors for
 * the current term life product.
 */
public final class TermLifePricingRules {

    public static final String PRICING_VERSION = "1.0";

    public static final BigDecimal BASE_RATE_PER_THOUSAND = new BigDecimal("1.50");

    private TermLifePricingRules() {
    }

    public static BigDecimal ageFactor(Age age) {

        Objects.requireNonNull(age);

        if (!age.isBetween(
                MIN_ENTRY_AGE,
                MAX_ENTRY_AGE
        )) {

            throw new IllegalArgumentException(
                    "Age is outside supported pricing bands."
            );
        }

        int years = age.years();

        if (years <= 30) {
            return BigDecimal.ONE;
        }

        if (years <= 40) {
            return new BigDecimal("1.20");
        }

        if (years <= 50) {
            return new BigDecimal("1.60");
        }

        return new BigDecimal("2.40");
    }

    public static BigDecimal termFactor(int term) {

        if (term < MIN_POLICY_TERM
                || term > MAX_POLICY_TERM) {

            throw new IllegalArgumentException(
                    "Unsupported policy term."
            );
        }

        if (term <= 10) {
            return new BigDecimal("0.90");
        }

        if (term <= 20) {
            return BigDecimal.ONE;
        }

        return new BigDecimal("1.15");
    }

    public static BigDecimal smokerFactor(boolean smoker) {

        return smoker
                ? new BigDecimal("1.50")
                : BigDecimal.ONE;
    }

    public static BigDecimal loadingFactor(PremiumLoading loading) {

        Objects.requireNonNull(loading);

        return BigDecimal.ONE.add(
                BigDecimal.valueOf(
                        loading.percentage()
                ).movePointLeft(2)
        );
    }
}