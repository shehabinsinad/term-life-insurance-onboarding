package com.insurance.onboarding.infrastructure.ml;

import com.insurance.onboarding.application.underwriting
        .MlPredictionContract;

/**
 * HTTP wire constants for the Python inference API.
 */
public final class MlApiContract {

    public static final String FEATURE_SCHEMA_VERSION =
            MlPredictionContract.FEATURE_SCHEMA_VERSION;
    public static final String PREDICTION_PATH = "/predict";
    public static final int MAX_RESPONSE_BYTES = 16 * 1024;

    private MlApiContract() {}
}