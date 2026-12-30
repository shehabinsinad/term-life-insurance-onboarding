package com.insurance.onboarding.application.underwriting;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Supported semantic contract for external ML predictions.
 */
public final class MlPredictionContract {

    public static final String FEATURE_SCHEMA_VERSION = "2.0";
    public static final String PERTURBATION = "PERTURBATION";
    public static final String SHAP_TREE = "SHAP_TREE";
    public static final int MIN_KEY_FACTORS = 1;
    public static final int MAX_KEY_FACTORS = 5;
    public static final BigDecimal MIN_RISK_SCORE = BigDecimal.ZERO;

    public static final BigDecimal MAX_RISK_SCORE =
            new BigDecimal("100");

    public static final BigDecimal SCORE_TOLERANCE =
            new BigDecimal("0.000000001");

    public static final BigDecimal SHAP_ADDITIVITY_TOLERANCE =
            new BigDecimal("0.0001");

    public static final Set<String> APPROVED_EXPLANATION_FEATURES =
            Set.of(
                    "age",
                    "bmi",
                    "smoker",
                    "consumes_alcohol",
                    "medical_conditions",
                    "family_history",
                    "takes_medication",
                    "occupation_category",
                    "hazardous_activities",
                    "high_risk_travel",
                    "sum_assured",
                    "cover_to_income_ratio"
            );

    private MlPredictionContract() {
    }
}