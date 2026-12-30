package com.insurance.onboarding.domain.shared;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Represents a non-negative monetary amount in INR.
 * Currency conversion is outside our single-product scope.
 */
public record Money(BigDecimal amount) {

    public Money {
        Objects.requireNonNull(amount, "Amount is required");

        if (amount.signum() < 0) {
            throw new IllegalArgumentException("Money cannot be negative");
        }

        amount = amount.stripTrailingZeros();
    }

    public Money add(Money other) {
        return new Money(amount.add(other.amount()));
    }

    public Money multiply(BigDecimal factor) {
        return new Money(amount.multiply(factor));
    }

    public boolean isGreaterThan(Money other) {
        return amount.compareTo(other.amount()) > 0;
    }
}