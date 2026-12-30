package com.insurance.onboarding.domain.proposal;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Represents a calculated body mass index.
 *
 * Rounded BMI is suitable for presentation, while
 * high-precision BMI is used for model inference.
 */
public record BodyMassIndex(BigDecimal value) {

    public BodyMassIndex {

        Objects.requireNonNull(value);

        if (value.signum() <= 0) {
            throw new IllegalArgumentException("BMI must be positive");
        }
    }

    /**
     * Preserves the existing two-decimal calculation
     * used by validation results.
     */
    public static BodyMassIndex calculate(
            BigDecimal heightCm,
            BigDecimal weightKg
    ) {

        BigDecimal denominator = heightSquared(heightCm, weightKg);

        return new BodyMassIndex(
                weightKg.divide(
                        denominator,
                        2,
                        RoundingMode.HALF_UP
                )
        );
    }

    /**
     * Calculates BMI without rounding to display precision.
     * DECIMAL128 provides sufficient precision before
     * conversion to the ML service's floating-point input.
     */
    public static BodyMassIndex calculateForRiskAssessment(
            BigDecimal heightCm,
            BigDecimal weightKg
    ) {

        BigDecimal denominator = heightSquared(heightCm, weightKg);

        return new BodyMassIndex(
                weightKg.divide(
                        denominator,
                        MathContext.DECIMAL128
                )
        );
    }

    private static BigDecimal heightSquared(
            BigDecimal heightCm,
            BigDecimal weightKg
    ) {

        Objects.requireNonNull(heightCm);
        Objects.requireNonNull(weightKg);

        if (heightCm.signum() <= 0
                || weightKg.signum() <= 0) {

            throw new IllegalArgumentException("Height and weight must be positive");
        }

        BigDecimal heightMetres = heightCm.movePointLeft(2);

        return heightMetres.multiply(heightMetres);
    }
}