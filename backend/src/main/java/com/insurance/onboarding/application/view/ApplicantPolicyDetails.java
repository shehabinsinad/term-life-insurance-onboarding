package com.insurance.onboarding.application.view;

/** Only the declared name is needed to identify the holder of the frozen contract. */
public record ApplicantPolicyDetails(String policyholderName, ApplicantPolicyView policy) {
    @Override
    public String toString() {
        return "ApplicantPolicyDetails[REDACTED]";
    }
}
