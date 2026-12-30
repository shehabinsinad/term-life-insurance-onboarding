package com.insurance.onboarding.application.underwriting;

import java.math.BigDecimal;

/**
 * External ML explanation factor awaiting contract validation.
 *
 * Contributions may be positive or negative.
 */
public record MlRiskFactor(
        String feature,
        BigDecimal contribution
) {

    @Override
    public String toString() {
        return "MlRiskFactor[redacted]";
    }
}