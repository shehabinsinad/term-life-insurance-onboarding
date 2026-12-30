package com.insurance.onboarding.infrastructure.ml;

import com.insurance.onboarding.application.underwriting.MlRiskEstimationException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Objects;

import static com.insurance.onboarding.domain.underwriting
        .UnderwritingFailureReason.INVALID_RESPONSE;

/**
 * Checks the structural integrity of an ML JSON response.
 *
 * Semantic validation of scores, versions and explanation
 * consistency is performed separately.
 */
@Component
public final class MlPredictionJsonDecoder {

    private final JsonMapper jsonMapper;
    public MlPredictionJsonDecoder(JsonMapper jsonMapper) {

        this.jsonMapper = Objects.requireNonNull(
                        jsonMapper,
                        "JSON mapper is required"
                ).rebuild()

                .enable(
                        DeserializationFeature
                                .FAIL_ON_READING_DUP_TREE_KEY
                )

                .enable(
                        DeserializationFeature
                                .FAIL_ON_TRAILING_TOKENS
                )

                .enable(
                        DeserializationFeature
                                .USE_BIG_DECIMAL_FOR_FLOATS
                )

                .build();
    }

    public MlPredictionResponseDto decode(byte[] responseBody) {

        try {

            JsonNode root = jsonMapper.readTree(responseBody);

            // Exact size plus the required fields below reject unknown and missing keys.
            requireObjectSize(root, 8);
            requireNumberOrNull(root.path("risk_score"));
            requireNumberOrNull(root.path("raw_prediction"));
            requireTextOrNull(root.path("model_version"));
            requireTextOrNull(root.path("feature_schema_version"));
            requireTextOrNull(root.path("explanation_method"));
            requireNumberOrNull(root.path("base_value"));
            requireNumberOrNull(root.path("other_factors_contribution"));

            validateFactors(root.path("key_factors"));

            return jsonMapper.treeToValue(
                    root,
                    MlPredictionResponseDto.class
            );

        } catch (MlRiskEstimationException exception) {
            throw exception;

        } catch (RuntimeException exception) {
            // Do not propagate parser errors containing
            // external response contents.
            throw invalidResponse();
        }
    }

    private void requireObjectSize(JsonNode node, int fieldCount) {
        if (node == null || !node.isObject() || node.size() != fieldCount) {
            throw invalidResponse();
        }
    }

    private void requireNumberOrNull(JsonNode node) {

        if (!node.isNull() && !node.isNumber()) {
            throw invalidResponse();
        }
    }

    private void requireTextOrNull(JsonNode node) {

        if (!node.isNull() && !node.isString()) {
            throw invalidResponse();
        }
    }

    private void validateFactors(JsonNode factors) {

        if (factors == null) {
            throw invalidResponse();
        }

        if (factors.isNull()) {
            // The semantic validator will reject this
            // missing required explanation list.
            return;
        }

        if (!factors.isArray()) {
            throw invalidResponse();
        }

        for (JsonNode factor : factors) {
            if (factor.isNull()) {
                // Preserve invalid entries for explicit
                // semantic validation in the application.
                continue;
            }

            requireObjectSize(factor, 2);
            requireTextOrNull(factor.path("feature"));
            requireNumberOrNull(factor.path("contribution"));
        }
    }

    private MlRiskEstimationException invalidResponse() {
        return new MlRiskEstimationException(INVALID_RESPONSE);
    }
}