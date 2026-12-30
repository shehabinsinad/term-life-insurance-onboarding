package com.insurance.onboarding.domain.proposal;

/**
 * Immutable value object representing the applicant's contact details.
 * Normalization supports consistent duplicate application detection.
 */
public record ContactDetails(String email, String phoneNumber) {

    public ContactDetails {
        if (!ApplicantInputRules.isValidEmail(email)) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }

        if (!ApplicantInputRules.isValidPhone(phoneNumber)) {
            throw new IllegalArgumentException("Enter a valid Indian mobile number.");
        }

        email = ApplicantInputRules.normalizeEmail(email);
        phoneNumber = ApplicantInputRules.normalizePhone(phoneNumber);
    }
}