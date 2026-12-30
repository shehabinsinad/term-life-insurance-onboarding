package com.insurance.onboarding.domain.proposal.risk;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Objects;

/**
 * Represents the ratio of total requested and existing
 * life cover to annual income.
 */
public record CoverToIncomeRatio(BigDecimal value) {

    public CoverToIncomeRatio {

        Objects.requireNonNull(
                value,
                "Cover-to-income ratio is required"
        );

        if (value.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Cover-to-income ratio must be positive"
            );
        }
    }

    public static CoverToIncomeRatio calculate(
            BigDecimal requestedCover,
            BigDecimal existingCover,
            BigDecimal annualIncome
    ) {

        Objects.requireNonNull(
                requestedCover,
                "Requested cover is required"
        );

        Objects.requireNonNull(
                existingCover,
                "Existing cover is required"
        );

        Objects.requireNonNull(
                annualIncome,
                "Annual income is required"
        );

        if (requestedCover.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Requested cover must be positive"
            );
        }

        if (existingCover.signum() < 0) {
            throw new IllegalArgumentException(
                    "Existing cover cannot be negative"
            );
        }

        if (annualIncome.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Annual income must be positive"
            );
        }

        BigDecimal totalCover = requestedCover.add(existingCover);

        BigDecimal ratio = totalCover.divide(
                annualIncome,
                MathContext.DECIMAL128
        );

        return new CoverToIncomeRatio(ratio);
    }
}