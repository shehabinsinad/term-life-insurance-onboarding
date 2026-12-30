package com.insurance.onboarding.domain.offer;

import com.insurance.onboarding.domain.pricing.PremiumBreakdown;
import com.insurance.onboarding.domain.pricing.PricingInput;
import com.insurance.onboarding.domain.underwriting.CoverageExclusion;
import com.insurance.onboarding.domain.underwriting.UnderwritingAssessment;

import java.util.Objects;
import java.util.Set;

/**
 * Immutable snapshot of the insurance terms presented
 * to an applicant.
 *
 * Acceptance must use these recorded terms rather than
 * recalculating the premium under potentially changed rules.
 */
public record InsuranceOfferTerms(
        PremiumBreakdown premiumBreakdown,
        Set<CoverageExclusion> exclusions,
        String underwritingPolicyVersion
) {

    public InsuranceOfferTerms {

        Objects.requireNonNull(
                premiumBreakdown,
                "Premium breakdown is required"
        );

        exclusions = Set.copyOf(
                Objects.requireNonNull(
                        exclusions,
                        "Coverage exclusions are required"
                )
        );

        Objects.requireNonNull(
                underwritingPolicyVersion,
                "Underwriting policy version is required"
        );

        if (underwritingPolicyVersion.isBlank()) {
            throw new IllegalArgumentException(
                    "Underwriting policy version cannot be blank"
            );
        }

        if (premiumBreakdown.annualPremium().amount().signum() <= 0) {
            throw new IllegalArgumentException(
                    "Offer premium must be positive"
            );
        }
    }

    /**
     * Builds offer terms from an eligible underwriting
     * assessment and its calculated premium.
     */
    public static InsuranceOfferTerms from(
            UnderwritingAssessment assessment,
            PremiumBreakdown premiumBreakdown
    ) {

        Objects.requireNonNull(
                assessment,
                "Underwriting assessment is required"
        );

        Objects.requireNonNull(
                premiumBreakdown,
                "Premium breakdown is required"
        );

        if (!assessment.isOfferEligible()) {
            throw new IllegalArgumentException(
                    "Referral assessments cannot generate offers"
            );
        }

        if (!assessment.loading().equals(premiumBreakdown.loading())) {

            throw new IllegalArgumentException(
                    "Premium loading must match underwriting assessment"
            );
        }

        return new InsuranceOfferTerms(
                premiumBreakdown,
                assessment.exclusions(),
                assessment.policyVersion()
        );
    }

    public PricingInput pricingInput() {
        return premiumBreakdown.input();
    }

    /**
     * An offer can have special terms through loading,
     * exclusions or both.
     */
    public boolean hasSpecialTerms() {
        return premiumBreakdown.loading().isApplied()
                || !exclusions.isEmpty();
    }
}