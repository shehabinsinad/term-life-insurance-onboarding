package com.insurance.onboarding.infrastructure.persistence.offer;

import com.insurance.onboarding.domain.pricing.PaymentFrequency;
import com.insurance.onboarding.domain.underwriting.CoverageExclusion;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Explicit JSON representation of immutable insurance terms.
 *
 * This persistence contract is independent of derived
 * domain properties and domain serialization conventions.
 */
public record InsuranceOfferTermsJson(
        Integer schemaVersion,
        PricingInputJson pricingInput,
        BigDecimal baseRatePerThousand,
        BigDecimal ageFactor,
        BigDecimal termFactor,
        BigDecimal smokerFactor,
        Integer loadingPercentage,
        BigDecimal baseAnnualPremium,
        BigDecimal standardAnnualPremium,
        BigDecimal loadingAmount,
        BigDecimal annualPremium,
        PaymentScheduleJson paymentSchedule,
        Set<CoverageExclusion> exclusions,
        String underwritingPolicyVersion,
        String pricingVersion
) {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    public record PricingInputJson(
            BigDecimal sumAssured,
            Integer entryAge,
            Integer policyTerm,
            Boolean smoker,
            PaymentFrequency paymentFrequency
    ) { }

    public record PaymentScheduleJson(
            PaymentFrequency frequency,
            BigDecimal regularInstallment,
            BigDecimal finalInstallment
    ) { }
}