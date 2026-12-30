package com.insurance.onboarding.domain.underwriting;

/**
 * Indicates an operation that violates the
 * underwriting aggregate's lifecycle rules.
 */
public class InvalidUnderwritingOperationException extends RuntimeException {

    public InvalidUnderwritingOperationException(
            String message
    ) {
        super(message);
    }
}