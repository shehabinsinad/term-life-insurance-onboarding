package com.insurance.onboarding.application.offer;

import com.insurance.onboarding.domain.pricing.PaymentFrequency;
import com.insurance.onboarding.domain.pricing.PricingInput;

import com.insurance.onboarding.domain.proposal.ProposalDetails;
import com.insurance.onboarding.domain.proposal.SumAssured;

import com.insurance.onboarding.domain.shared.Age;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Constructs pricing input from validated proposal details.
 *
 * Entry age is calculated using the original successful
 * submission assessment date.
 */
public final class PricingInputMapper {

    public PricingInput map(
            ProposalDetails details,
            LocalDate assessmentDate
    ) {

        Objects.requireNonNull(
                details,
                "Proposal details are required"
        );

        Objects.requireNonNull(
                assessmentDate,
                "Submission assessment date is required"
        );

        var applicant = details.applicantDetails();
        var coverage = details.coverageRequirements();
        var health = details.healthDeclaration();

        Age entryAge = Age.calculate(
                applicant.dateOfBirth(),
                assessmentDate
        );

        SumAssured sumAssured = SumAssured.of(
                coverage.sumAssured()
        );

        Boolean smoker = Objects.requireNonNull(
                health.smoker(),
                "Smoking declaration is required"
        );

        int policyTerm = Objects.requireNonNull(
                coverage.policyTerm(),
                "Policy term is required"
        );

        PaymentFrequency frequency =
                parsePaymentFrequency(
                        coverage.paymentFrequency()
                );

        return new PricingInput(
                sumAssured,
                entryAge,
                policyTerm,
                smoker,
                frequency
        );
    }

    private PaymentFrequency parsePaymentFrequency(String value) {

        Objects.requireNonNull(
                value,
                "Payment frequency is required"
        );

        try {

            return PaymentFrequency.valueOf(value);

        } catch (IllegalArgumentException exception) {

            throw new IllegalArgumentException(
                    "Unsupported payment frequency"
            );
        }
    }
}