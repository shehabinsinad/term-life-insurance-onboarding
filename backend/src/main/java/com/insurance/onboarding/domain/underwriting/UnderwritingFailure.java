package com.insurance.onboarding.domain.underwriting;

import java.time.Instant;
import java.util.Objects;

/**
 * Records the most recent unsuccessful underwriting
 * attempt without treating it as an insurance decision.
 */
public record UnderwritingFailure(
        int attemptNumber,
        UnderwritingFailureReason reason,
        Instant occurredAt
) {

    public UnderwritingFailure {

        if (attemptNumber < 1) {
            throw new IllegalArgumentException(
                    "Attempt number must be positive."
            );
        }

        Objects.requireNonNull(
                reason,
                "Underwriting failure reason is required"
        );

        Objects.requireNonNull(
                occurredAt,
                "Failure timestamp is required"
        );
    }
}