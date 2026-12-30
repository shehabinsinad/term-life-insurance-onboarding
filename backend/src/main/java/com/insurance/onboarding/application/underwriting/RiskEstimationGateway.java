package com.insurance.onboarding.application.underwriting;

/**
 * Application port for obtaining an external ML risk prediction.
 *
 * Implementations are responsible for external communication
 * and technical failure classification.
 *
 * Prediction validation and underwriting decisions remain
 * separate responsibilities.
 */
public interface RiskEstimationGateway {
    MlRiskPrediction estimate(MlRiskFeatures features);
}