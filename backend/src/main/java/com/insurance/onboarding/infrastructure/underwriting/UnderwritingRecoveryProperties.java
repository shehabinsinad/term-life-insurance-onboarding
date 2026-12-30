package com.insurance.onboarding.infrastructure.underwriting;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Objects;

/**
 * Operational configuration for underwriting recovery.
 *
 * Recovery thresholds are independent of underwriting
 * decision rules and the domain attempt budget.
 */
@ConfigurationProperties(
        prefix = "underwriting.recovery"
)
public record UnderwritingRecoveryProperties(

        boolean enabled,
        Duration interruptedAttemptThreshold,
        Duration unstartedProposalThreshold,
        Duration scanInterval,
        int batchSize

) {

    public UnderwritingRecoveryProperties {

        requirePositive(
                interruptedAttemptThreshold,
                "Interrupted attempt threshold"
        );

        requirePositive(
                unstartedProposalThreshold,
                "Unstarted proposal threshold"
        );

        requirePositive(
                scanInterval,
                "Recovery scan interval"
        );

        if (batchSize < 1 || batchSize > 100) {

            throw new IllegalArgumentException(
                    "Recovery batch size must be between 1 and 100"
            );
        }
    }

    private static void requirePositive(
            Duration duration,
            String field
    ) {

        Objects.requireNonNull(
                duration,
                field + " is required"
        );

        if (duration.isNegative() || duration.isZero()) {

            throw new IllegalArgumentException(
                    field + " must be positive"
            );
        }
    }
}