package com.insurance.onboarding.domain.proposal;

import com.insurance.onboarding.domain.shared.Money;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Represents the insured amount payable under the
 * policy, subject to its contractual terms.
 */
public record SumAssured(Money value) {

    public SumAssured {
        Objects.requireNonNull(value);

        if (value.amount().signum() <= 0) {
            throw new IllegalArgumentException("Sum assured must be positive");
        }
    }

    public static SumAssured of(BigDecimal amount) {
        return new SumAssured(new Money(amount));
    }
}