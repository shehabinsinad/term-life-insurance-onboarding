package com.insurance.onboarding.application.offer;

/**
 * Explicit applicant confirmation of the
 * original persisted insurance offer terms.
 *
 * Financial values must not be supplied
 * through this command.
 */
public record AcceptInsuranceOfferCommand(Boolean termsAccepted) {
    public boolean hasAcceptedTerms() {
        return Boolean.TRUE.equals(termsAccepted);
    }
}