package com.insurance.onboarding.infrastructure.underwriting;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Operational settings for automatic underwriting
 * execution after successful proposal submission.
 */
@ConfigurationProperties(
        prefix = "underwriting.execution"
)
public record UnderwritingExecutionProperties(

        boolean enabled,
        int queueCapacity,
        int shutdownAwaitSeconds

) {

    public UnderwritingExecutionProperties {

        if (queueCapacity < 1 || queueCapacity > 100) {

            throw new IllegalArgumentException(
                    "Underwriting queue capacity "
                            + "must be between 1 and 100"
            );
        }

        if (shutdownAwaitSeconds < 1 || shutdownAwaitSeconds > 60) {

            throw new IllegalArgumentException(
                    "Underwriting shutdown wait "
                            + "must be between 1 and 60 seconds"
            );
        }
    }
}