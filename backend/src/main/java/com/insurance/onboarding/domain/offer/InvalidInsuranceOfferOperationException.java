package com.insurance.onboarding.domain.offer;

/**
 * Indicates an attempt to perform an operation
 * incompatible with the current offer lifecycle.
 */
public final class InvalidInsuranceOfferOperationException extends RuntimeException {

    public InvalidInsuranceOfferOperationException(String message) {
        super(message);
    }
}