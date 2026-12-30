package com.insurance.onboarding.domain.policy;

import com.insurance.onboarding.domain.offer.InsuranceOfferTerms;

import com.insurance.onboarding.domain.pricing.PremiumBreakdown;
import com.insurance.onboarding.domain.pricing.PricingInput;

import com.insurance.onboarding.domain.underwriting.CoverageExclusion;

import java.util.Objects;
import java.util.Set;

/**
 * Immutable snapshot of the commercial terms
 * agreed to by the policyholder.
 *
 * Issuance must not recalculate premiums.
 */
public record PolicyTerms(
        PremiumBreakdown premiumBreakdown,
        Set<CoverageExclusion> exclusions,
        String underwritingPolicyVersion
) {

    public PolicyTerms {

        Objects.requireNonNull(
                premiumBreakdown,
                "Premium breakdown is required"
        );

        exclusions = Set.copyOf(
                Objects.requireNonNull(exclusions)
        );

        if (underwritingPolicyVersion == null
                || underwritingPolicyVersion.isBlank()) {

            throw new IllegalArgumentException(
                    "Underwriting policy version is required"
            );
        }
    }

    public static PolicyTerms from(InsuranceOfferTerms offerTerms) {

        Objects.requireNonNull(offerTerms);

        return new PolicyTerms(
                offerTerms.premiumBreakdown(),
                offerTerms.exclusions(),
                offerTerms.underwritingPolicyVersion()
        );
    }

    public PricingInput pricingInput() {
        return premiumBreakdown.input();
    }

    public boolean hasSpecialTerms() {
        return premiumBreakdown.loading().isApplied()
                || !exclusions.isEmpty();
    }
}