package com.insurance.onboarding.application.underwriting;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Prediction received from the external ML service.
 *
 * This is not a validated underwriting assessment.
 * Its contents must pass the ML response contract validator
 * before conversion into domain objects.
 */
public record MlRiskPrediction(

        BigDecimal riskScore,
        BigDecimal rawPrediction,
        String modelVersion,
        String featureSchemaVersion,
        String explanationMethod,
        BigDecimal baseValue,
        List<MlRiskFactor> keyFactors,
        BigDecimal otherFactorsContribution
) {

    public MlRiskPrediction {

        // Preserve missing values for explicit contract validation.
        // Do not silently replace a missing factor list with an
        // empty collection.
        if (keyFactors != null) {
            keyFactors = Collections.unmodifiableList(
                    new ArrayList<>(keyFactors)
            );
        }
    }

    /**
     * External prediction details must not appear in ordinary
     * application logs.
     */
    @Override
    public String toString() {
        return "MlRiskPrediction[redacted]";
    }
}