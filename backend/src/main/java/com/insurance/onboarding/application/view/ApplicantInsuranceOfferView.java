package com.insurance.onboarding.application.view;

import com.insurance.onboarding.domain.offer.InsuranceOfferStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Applicant-facing projection of persisted
 * insurance offer terms.
 */
public record ApplicantInsuranceOfferView(
        InsuranceOfferStatus status,
        BigDecimal sumAssured,
        int policyTerm,
        int entryAge,
        Instant createdAt,
        ApplicantPremiumView premium,
        List<ApplicantCoverageExclusionView> exclusions
) {

    public ApplicantInsuranceOfferView {

        Objects.requireNonNull(status);
        Objects.requireNonNull(sumAssured);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(premium);

        exclusions = List.copyOf(Objects.requireNonNull(exclusions));

        if (sumAssured.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Sum assured must be positive"
            );
        }

        if (policyTerm <= 0 || entryAge <= 0) {
            throw new IllegalArgumentException(
                    "Invalid coverage information"
            );
        }
    }
}