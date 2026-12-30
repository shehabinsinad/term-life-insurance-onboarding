package com.insurance.onboarding.domain.underwriting;

/**
 * Technical reasons why an underwriting attempt
 * could not produce a persisted assessment.
 */
public enum UnderwritingFailureReason {
    SERVICE_UNAVAILABLE,
    TIMEOUT,
    INVALID_RESPONSE,
    NO_RESPONSE,
    INTERRUPTED_ATTEMPT
}