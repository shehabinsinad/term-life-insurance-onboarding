package com.insurance.onboarding.domain.offer;

/**
 * Lifecycle of an insurance offer, independently of
 * the overall proposal lifecycle.
 */
public enum InsuranceOfferStatus {

    OPEN,
    ACCEPTED,
    REJECTED,
    WITHDRAWN;

    public boolean isTerminal() {
        return this != OPEN;
    }
}