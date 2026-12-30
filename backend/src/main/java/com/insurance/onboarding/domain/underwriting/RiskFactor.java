package com.insurance.onboarding.domain.underwriting;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Represents a feature's contribution to an AI risk assessment.
 * <p>
 * Positive contributions increase estimated risk.
 * Negative contributions decrease estimated risk.
 */
public record RiskFactor(

        String feature,
        BigDecimal contribution

) {

    public RiskFactor {

        if (feature == null || feature.isBlank()) {

            throw new IllegalArgumentException(
                    "Risk factor feature is required."
            );
        }

        feature = feature.strip();

        Objects.requireNonNull(
                contribution,
                "Risk factor contribution is required"
        );
    }
}