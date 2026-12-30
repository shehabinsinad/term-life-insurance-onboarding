package com.insurance.onboarding.domain.underwriting;

import java.util.List;
import java.util.Objects;

/**
 * Represents a usable AI-generated risk estimation.
 *
 * This contains model evidence, not the final
 * insurance underwriting decision.
 */
public record RiskEstimation(

        RiskScore score,
        List<RiskFactor> keyFactors,
        String modelVersion

) {

    public RiskEstimation {

        Objects.requireNonNull(
                score,
                "Risk score is required"
        );

        keyFactors = List.copyOf(
                Objects.requireNonNull(
                        keyFactors,
                        "Risk factors are required"
                )
        );

        if (keyFactors.isEmpty()) {

            throw new IllegalArgumentException(
                    "Risk estimation requires explanatory factors."
            );
        }

        if (modelVersion == null
                || modelVersion.isBlank()) {

            throw new IllegalArgumentException(
                    "Model version is required."
            );
        }

        modelVersion = modelVersion.strip();
    }
}