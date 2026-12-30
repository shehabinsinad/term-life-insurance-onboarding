package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.underwriting.RiskEstimation;
import com.insurance.onboarding.domain.underwriting.RiskFactor;
import com.insurance.onboarding.domain.underwriting.RiskScore;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static com.insurance.onboarding.application.underwriting
        .MlPredictionContract.*;

import static com.insurance.onboarding.domain.underwriting
        .UnderwritingFailureReason.INVALID_RESPONSE;

import static com.insurance.onboarding.domain.underwriting
        .UnderwritingFailureReason.NO_RESPONSE;

/**
 * Validates external ML predictions before creating
 * trusted underwriting-domain risk estimations.
 *
 * Does not perform HTTP communication, classify risk bands
 * or determine underwriting decisions.
 */
public final class MlPredictionValidator {

    private final String expectedModelVersion;

    public MlPredictionValidator(String expectedModelVersion) {

        this.expectedModelVersion =
                Objects.requireNonNull(
                        expectedModelVersion,
                        "Expected model version is required"
                );

        if (expectedModelVersion.isBlank()
                || expectedModelVersion.length() > 100
                || !expectedModelVersion.equals(
                expectedModelVersion.strip()
        )) {
            throw new IllegalArgumentException(
                    "Expected model version is invalid"
            );
        }
    }

    public ValidatedMlPrediction validate(MlRiskPrediction prediction) {

        if (prediction == null) {
            throw new MlRiskEstimationException(
                    NO_RESPONSE
            );
        }

        validateVersions(prediction);
        validateScores(prediction);
        validateFactors(prediction.keyFactors());
        validateExplanation(prediction);

        RiskScore normalizedScore =
                normalizeScore(
                        prediction.riskScore()
                );

        List<RiskFactor> factors =
                prediction.keyFactors()
                        .stream()
                        .map(
                                factor -> new RiskFactor(
                                        factor.feature(),
                                        factor.contribution()
                                )
                        )
                        .toList();

        RiskEstimation estimation =
                new RiskEstimation(
                        normalizedScore,
                        factors,
                        prediction.modelVersion()
                );

        return new ValidatedMlPrediction(
                estimation,
                prediction
        );
    }

    private void validateVersions(MlRiskPrediction prediction) {

        require(
                expectedModelVersion.equals(
                        prediction.modelVersion()
                )
        );

        require(
                FEATURE_SCHEMA_VERSION.equals(
                        prediction.featureSchemaVersion()
                )
        );
    }

    private void validateScores(MlRiskPrediction prediction) {

        BigDecimal score = prediction.riskScore();
        BigDecimal rawPrediction = prediction.rawPrediction();

        requireFinite(score);
        requireFinite(rawPrediction);

        require(score.compareTo(MIN_RISK_SCORE) >= 0);

        require(score.compareTo(MAX_RISK_SCORE) <= 0);

        BigDecimal clippedPrediction =
                rawPrediction
                        .max(MIN_RISK_SCORE)
                        .min(MAX_RISK_SCORE);

        BigDecimal difference =
                score.subtract(clippedPrediction)
                        .abs();

        require(
                difference.compareTo(
                        SCORE_TOLERANCE
                ) <= 0
        );
    }

    private void validateFactors(List<MlRiskFactor> factors) {

        require(factors != null);

        require(
                factors.size() >= MIN_KEY_FACTORS
                        && factors.size() <= MAX_KEY_FACTORS
        );

        Set<String> encounteredFeatures = new HashSet<>();

        for (MlRiskFactor factor : factors) {

            require(factor != null);
            require(factor.feature() != null);

            require(
                    APPROVED_EXPLANATION_FEATURES.contains(
                            factor.feature()
                    )
            );

            require(
                    encounteredFeatures.add(
                            factor.feature()
                    )
            );

            requireFinite(
                    factor.contribution()
            );
        }
    }

    private void validateExplanation(MlRiskPrediction prediction) {

        String method = prediction.explanationMethod();

        if (PERTURBATION.equals(method)) {
            validatePerturbation(prediction);
            return;
        }

        if (SHAP_TREE.equals(method)) {
            validateShap(prediction);
            return;
        }

        throw invalidResponse();
    }

    private void validatePerturbation(MlRiskPrediction prediction) {

        require(prediction.baseValue() == null);
        require(prediction.otherFactorsContribution() == null);

        // Perturbation contributions are not required
        // to sum to the original model prediction.
    }

    private void validateShap(MlRiskPrediction prediction) {

        requireFinite(prediction.baseValue());
        requireFinite(prediction.otherFactorsContribution());

        BigDecimal reconstructedPrediction =
                prediction.baseValue()
                        .add(
                                prediction.otherFactorsContribution()
                        );

        for (MlRiskFactor factor :
                prediction.keyFactors()) {

            reconstructedPrediction =
                    reconstructedPrediction.add(
                            factor.contribution()
                    );
        }

        BigDecimal difference =
                reconstructedPrediction
                        .subtract(
                                prediction.rawPrediction()
                        )
                        .abs();

        require(
                difference.compareTo(
                        SHAP_ADDITIVITY_TOLERANCE
                ) <= 0
        );
    }

    private RiskScore normalizeScore(BigDecimal score) {

        int normalizedScore =
                score.setScale(
                        0,
                        RoundingMode.HALF_UP
                ).intValueExact();

        return new RiskScore(
                normalizedScore
        );
    }

    private void requireFinite(BigDecimal value) {

        require(value != null);

        /*
         * BigDecimal cannot represent NaN or infinity.
         * Also reject magnitudes outside the finite
         * floating-point range supported by Python.
         */
        require(Double.isFinite(value.doubleValue()));

        /*
         * Reject excessively large decimal representations
         * before subsequent arithmetic operations.
         */
        require(
                value.precision() <= 1000
                        && value.scale() >= -1000
                        && value.scale() <= 1000
        );
    }

    private void require(boolean condition) {
        if (!condition) {
            throw invalidResponse();
        }
    }

    private MlRiskEstimationException invalidResponse() {
        return new MlRiskEstimationException(INVALID_RESPONSE);
    }
}