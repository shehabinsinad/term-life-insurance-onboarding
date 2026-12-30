package com.insurance.onboarding.domain.underwriting;

/**
 * Represents a normalized underwriting risk score
 * between 0 and 100, inclusive.
 * <p>
 * A higher score represents greater assessed risk.
 */
public record RiskScore(int value) {

    public static final int MIN_VALUE = 0;
    public static final int MAX_VALUE = 100;

    public RiskScore {

        if (value < MIN_VALUE || value > MAX_VALUE) {

            throw new IllegalArgumentException(
                    "Risk score must be between 0 and 100."
            );
        }
    }
}