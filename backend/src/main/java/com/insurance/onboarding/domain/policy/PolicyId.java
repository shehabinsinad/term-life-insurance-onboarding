package com.insurance.onboarding.domain.policy;

import java.util.Objects;
import java.util.UUID;

/**
 * Internal identity of an issued policy.
 */
public record PolicyId(UUID value) {

    public PolicyId {
        Objects.requireNonNull(value, "Policy ID cannot be null");
    }

    public static PolicyId generate() {
        return new PolicyId(UUID.randomUUID());
    }
}