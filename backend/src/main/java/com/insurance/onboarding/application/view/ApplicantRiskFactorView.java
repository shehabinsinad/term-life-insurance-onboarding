package com.insurance.onboarding.application.view;

import java.util.Objects;

/**
 * Understandable applicant-facing risk explanation.
 *
 * Does not disclose raw model contribution values.
 */
public record ApplicantRiskFactorView(
        String label,
        String description,
        RiskFactorDirection direction
) {

    public ApplicantRiskFactorView {

        Objects.requireNonNull(label);
        Objects.requireNonNull(description);
        Objects.requireNonNull(direction);

        if (label.isBlank() || description.isBlank()) {
            throw new IllegalArgumentException(
                    "Risk factor explanation must not be blank"
            );
        }
    }
}