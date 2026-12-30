package com.insurance.onboarding.domain.underwriting;

import java.util.Objects;

/**
 * Defines the current product's deterministic
 * risk classification and premium loading rules.
 */
public final class UnderwritingRiskRules {

    public static final String POLICY_VERSION = "1.0";
    private static final int LOW_RISK_MAX = 30;
    private static final int MEDIUM_RISK_MAX = 60;
    private static final int HIGH_RISK_MAX = 80;
    private static final int FIRST_LOADING_MAX = 40;
    private static final int SECOND_LOADING_MAX = 50;

    private UnderwritingRiskRules() {}

    public static RiskBand classify(RiskScore score) {

        Objects.requireNonNull(
                score,
                "Risk score is required"
        );

        int value = score.value();

        if (value <= LOW_RISK_MAX) {
            return RiskBand.LOW;
        }

        if (value <= MEDIUM_RISK_MAX) {
            return RiskBand.MEDIUM;
        }

        if (value <= HIGH_RISK_MAX) {
            return RiskBand.HIGH;
        }

        return RiskBand.VERY_HIGH;
    }

    public static boolean requiresReferral(RiskBand band) {

        Objects.requireNonNull(
                band,
                "Risk band is required"
        );

        return band == RiskBand.HIGH || band == RiskBand.VERY_HIGH;
    }

    /**
     * Calculates the loading for an offer-eligible
     * risk score.
     *
     * Referred applications do not receive premiums.
     */
    public static PremiumLoading loadingFor(RiskScore score) {

        RiskBand band = classify(score);

        if (requiresReferral(band)) {
            throw new IllegalArgumentException(
                    "Referred risk scores are not eligible for premium loading."
            );
        }

        int value = score.value();

        if (value <= LOW_RISK_MAX) {
            return PremiumLoading.NONE;
        }

        if (value <= FIRST_LOADING_MAX) {
            return new PremiumLoading(25);
        }

        if (value <= SECOND_LOADING_MAX) {
            return new PremiumLoading(50);
        }

        return new PremiumLoading(75);
    }
}