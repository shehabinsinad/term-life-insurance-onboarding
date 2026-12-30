package com.insurance.onboarding.application.view;

import com.insurance.onboarding.domain.underwriting.RiskBand;

import java.util.List;
import java.util.Objects;

/**
 * Privacy-safe applicant-facing underwriting result.
 *
 * Internal assessments and technical evidence must
 * never be serialized directly into this response.
 */
public record ApplicantUnderwritingView(
        ApplicantUnderwritingOutcome outcome,
        String message,
        RiskBand riskBand,
        List<ApplicantRiskFactorView> riskFactors,
        ApplicantInsuranceOfferView offer
) {

    public ApplicantUnderwritingView {

        Objects.requireNonNull(outcome);
        Objects.requireNonNull(message);

        if (message.isBlank()) {
            throw new IllegalArgumentException(
                    "Underwriting message must not be blank"
            );
        }

        riskFactors = List.copyOf(Objects.requireNonNull(riskFactors));

        boolean accepted = outcome == ApplicantUnderwritingOutcome.ACCEPTED
                || outcome == ApplicantUnderwritingOutcome.ACCEPTED_WITH_TERMS;

        if (accepted) {
            Objects.requireNonNull(
                    riskBand,
                    "Accepted assessment requires a risk band"
            );

            Objects.requireNonNull(
                    offer,
                    "Accepted assessment requires an offer"
            );

            if (riskBand != RiskBand.LOW && riskBand != RiskBand.MEDIUM) {
                throw new IllegalArgumentException(
                        "Accepted assessment has invalid risk band"
                );
            }

        } else {

            if (riskBand != null
                    || !riskFactors.isEmpty()
                    || offer != null) {

                throw new IllegalArgumentException(
                        "Non-accepted outcome must not disclose "
                                + "risk evidence or offer terms"
                );
            }
        }
    }

    /**
     * Creates a response without model evidence
     * or insurance offer information.
     */
    public static ApplicantUnderwritingView statusOnly(
            ApplicantUnderwritingOutcome outcome,
            String message
    ) {
        return new ApplicantUnderwritingView(
                outcome,
                message,
                null,
                List.of(),
                null
        );
    }
}