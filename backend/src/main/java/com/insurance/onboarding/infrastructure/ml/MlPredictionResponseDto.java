package com.insurance.onboarding.infrastructure.ml;

import com.fasterxml.jackson.annotation.JsonProperty;

import com.insurance.onboarding.application.underwriting.MlRiskFactor;
import com.insurance.onboarding.application.underwriting.MlRiskPrediction;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Wire representation of an external ML prediction.
 *
 * Deserialization does not establish that the response
 * is semantically valid for underwriting.
 */
public record MlPredictionResponseDto(

        @JsonProperty("risk_score")
        BigDecimal riskScore,

        @JsonProperty("raw_prediction")
        BigDecimal rawPrediction,

        @JsonProperty("model_version")
        String modelVersion,

        @JsonProperty("feature_schema_version")
        String featureSchemaVersion,

        @JsonProperty("explanation_method")
        String explanationMethod,

        @JsonProperty("base_value")
        BigDecimal baseValue,

        @JsonProperty("key_factors")
        List<RiskFactorDto> keyFactors,

        @JsonProperty("other_factors_contribution")
        BigDecimal otherFactorsContribution

) {

    public MlPredictionResponseDto {

        if (keyFactors != null) {
            keyFactors = Collections.unmodifiableList(
                    new ArrayList<>(keyFactors)
            );
        }
    }

    public MlRiskPrediction toApplicationPrediction() {

        List<MlRiskFactor> factors = keyFactors == null
                ? null
                : keyFactors.stream()
                .map(factor -> factor == null
                        ? null
                        : factor.toApplicationFactor())
                .toList();

        return new MlRiskPrediction(
                riskScore,
                rawPrediction,
                modelVersion,
                featureSchemaVersion,
                explanationMethod,
                baseValue,
                factors,
                otherFactorsContribution
        );
    }

    @Override
    public String toString() {
        return "MlPredictionResponseDto[redacted]";
    }

    public record RiskFactorDto(

            @JsonProperty("feature")
            String feature,

            @JsonProperty("contribution")
            BigDecimal contribution

    ) {

        private MlRiskFactor toApplicationFactor() {
            return new MlRiskFactor(
                    feature,
                    contribution
            );
        }

        @Override
        public String toString() {
            return "RiskFactorDto[redacted]";
        }
    }
}