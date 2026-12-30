package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.underwriting.RiskEstimation;

import java.util.Objects;

/**
 * Result of successful ML prediction validation.
 *
 * Retains the trusted domain estimation together with
 * the original validated model response for audit evidence.
 */
public final class ValidatedMlPrediction {

    private final RiskEstimation riskEstimation;
    private final MlRiskPrediction prediction;

    // Package-private: constructed by the application validator.
    ValidatedMlPrediction(
            RiskEstimation riskEstimation,
            MlRiskPrediction prediction
    ) {
        this.riskEstimation = Objects.requireNonNull(riskEstimation);
        this.prediction = Objects.requireNonNull(prediction);
    }

    public RiskEstimation riskEstimation() {
        return riskEstimation;
    }

    public MlRiskPrediction prediction() {
        return prediction;
    }

    @Override
    public String toString() {
        return "ValidatedMlPrediction[redacted]";
    }
}