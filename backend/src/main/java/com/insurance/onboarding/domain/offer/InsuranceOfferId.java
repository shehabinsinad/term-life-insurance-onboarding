package com.insurance.onboarding.domain.offer;

import java.util.Objects;
import java.util.UUID;

/**
 * Internal identity of an insurance offer.
 */
public record InsuranceOfferId(UUID value) {

    public InsuranceOfferId {
        Objects.requireNonNull(
                value,
                "Insurance offer ID is required"
        );
    }

    public static InsuranceOfferId generate() {
        return new InsuranceOfferId(UUID.randomUUID());
    }
}