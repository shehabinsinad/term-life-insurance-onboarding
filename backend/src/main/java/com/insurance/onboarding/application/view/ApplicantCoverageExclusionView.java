package com.insurance.onboarding.application.view;

import java.util.Objects;

/**
 * Applicant-facing description of an additional
 * coverage exclusion included in an insurance offer.
 */
public record ApplicantCoverageExclusionView(
        String code,
        String label,
        String description
) {

    public ApplicantCoverageExclusionView {
        Objects.requireNonNull(code);
        Objects.requireNonNull(label);
        Objects.requireNonNull(description);

        if (code.isBlank()
                || label.isBlank()
                || description.isBlank()) {

            throw new IllegalArgumentException(
                    "Coverage exclusion information must not be blank"
            );
        }
    }
}