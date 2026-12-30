package com.insurance.onboarding.infrastructure.persistence.policy;

import com.insurance.onboarding.domain.policy.PolicyTerms;

import com.insurance.onboarding.domain.pricing.PaymentFrequency;
import com.insurance.onboarding.domain.pricing.PaymentSchedule;
import com.insurance.onboarding.domain.pricing.PremiumBreakdown;
import com.insurance.onboarding.domain.pricing.PricingInput;

import com.insurance.onboarding.domain.proposal.SumAssured;

import com.insurance.onboarding.domain.shared.Age;
import com.insurance.onboarding.domain.shared.Money;

import com.insurance.onboarding.domain.underwriting.CoverageExclusion;
import com.insurance.onboarding.domain.underwriting.PremiumLoading;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Set;

/**
 * Explicit, versioned persistence representation
 * of the original accepted commercial terms.
 *
 * Financial values are restored rather than
 * recalculated.
 */
record PolicyTermsJson(

        int schemaVersion,

        BigDecimal sumAssured,
        int entryAge,
        int policyTerm,
        Boolean smoker,

        PaymentFrequency paymentFrequency,

        BigDecimal baseRatePerThousand,
        BigDecimal ageFactor,
        BigDecimal termFactor,
        BigDecimal smokerFactor,

        int loadingPercentage,

        BigDecimal baseAnnualPremium,
        BigDecimal standardAnnualPremium,
        BigDecimal loadingAmount,
        BigDecimal annualPremium,

        BigDecimal regularInstallment,
        BigDecimal finalInstallment,

        Set<CoverageExclusion> exclusions,

        String pricingVersion,
        String underwritingPolicyVersion

) {

    private static final int CURRENT_SCHEMA_VERSION = 1;

    PolicyTermsJson {

        exclusions = Set.copyOf(
                Objects.requireNonNull(exclusions)
        );
    }

    static PolicyTermsJson from(PolicyTerms terms) {

        Objects.requireNonNull(terms);

        PremiumBreakdown premium = terms.premiumBreakdown();
        PricingInput input = premium.input();
        PaymentSchedule schedule = premium.paymentSchedule();

        return new PolicyTermsJson(

                CURRENT_SCHEMA_VERSION,

                input.sumAssured().value().amount(),
                input.entryAge().years(),
                input.policyTerm(),
                input.smoker(),

                input.paymentFrequency(),

                premium.baseRatePerThousand(),
                premium.ageFactor(),
                premium.termFactor(),
                premium.smokerFactor(),

                premium.loading().percentage(),

                premium.baseAnnualPremium().amount(),
                premium.standardAnnualPremium().amount(),
                premium.loadingAmount().amount(),
                premium.annualPremium().amount(),

                schedule.regularInstallment().amount(),
                schedule.finalInstallment().amount(),

                terms.exclusions(),

                premium.pricingVersion(),
                terms.underwritingPolicyVersion()
        );
    }

    PolicyTerms toDomain() {

        if (schemaVersion != CURRENT_SCHEMA_VERSION) {

            throw new IllegalStateException(
                    "Unsupported policy terms snapshot schema"
            );
        }

        Objects.requireNonNull(
                smoker,
                "Persisted smoker declaration is required"
        );

        PricingInput input = new PricingInput(
                SumAssured.of(sumAssured),
                new Age(entryAge),
                policyTerm,
                smoker,
                paymentFrequency
        );

        PaymentSchedule schedule = new PaymentSchedule(
                paymentFrequency,
                new Money(regularInstallment),
                new Money(finalInstallment)
        );

        PremiumBreakdown premium = new PremiumBreakdown(
                        input,
                        baseRatePerThousand,
                        ageFactor,
                        termFactor,
                        smokerFactor,

                        new PremiumLoading(loadingPercentage),
                        new Money(baseAnnualPremium),
                        new Money(standardAnnualPremium),
                        new Money(loadingAmount),
                        new Money(annualPremium),

                        schedule,
                        pricingVersion
                );

        return new PolicyTerms(
                premium,
                exclusions,
                underwritingPolicyVersion
        );
    }

    @Override
    public String toString() {
        return "PolicyTermsJson[REDACTED]";
    }
}