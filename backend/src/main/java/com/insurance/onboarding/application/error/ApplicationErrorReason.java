package com.insurance.onboarding.application.error;

public enum ApplicationErrorReason {
    ACCOUNT_OPEN_PROPOSAL("You already have an open application. Continue it from My Applications."),
    EMAIL_ALREADY_REGISTERED("An account with this email already exists."),
    PROPOSAL_NOT_FOUND("No application found for the provided reference"),
    POLICY_NOT_FOUND("Policy not found."),
    OFFER_ACCEPTANCE_REQUIRED("You must explicitly accept the insurance offer terms.");

    private final String message;

    ApplicationErrorReason(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }
}
