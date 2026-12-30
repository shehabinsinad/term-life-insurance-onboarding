package com.insurance.onboarding.domain.pricing;

import com.insurance.onboarding.domain.proposal.SumAssured;
import com.insurance.onboarding.domain.shared.Age;

import java.util.Objects;

import static com.insurance.onboarding.domain.proposal.validation
        .TermLifeEligibilityRules.*;

/**
 * Contains the validated product information required
 * for term life premium calculation.
 */
public record PricingInput(

        SumAssured sumAssured,
        Age entryAge,
        int policyTerm,
        boolean smoker,
        PaymentFrequency paymentFrequency

) {

    public PricingInput {

        Objects.requireNonNull(
                sumAssured,
                "Sum assured is required"
        );

        Objects.requireNonNull(
                entryAge,
                "Entry age is required"
        );

        Objects.requireNonNull(
                paymentFrequency,
                "Payment frequency is required"
        );

        if (!entryAge.isBetween(
                MIN_ENTRY_AGE,
                MAX_ENTRY_AGE
        )) {
            throw new IllegalArgumentException(
                    "Entry age is outside product eligibility."
            );
        }

        if (policyTerm < MIN_POLICY_TERM
                || policyTerm > MAX_POLICY_TERM) {

            throw new IllegalArgumentException(
                    "Policy term is outside product eligibility."
            );
        }

        if (entryAge.afterYears(policyTerm).years()
                > MAX_MATURITY_AGE) {

            throw new IllegalArgumentException(
                    "Maturity age exceeds the product limit."
            );
        }

        var amount = sumAssured.value().amount();

        if (amount.compareTo(MIN_SUM_ASSURED) < 0
                || amount.compareTo(MAX_SUM_ASSURED) > 0) {

            throw new IllegalArgumentException(
                    "Sum assured is outside product eligibility."
            );
        }
    }
}