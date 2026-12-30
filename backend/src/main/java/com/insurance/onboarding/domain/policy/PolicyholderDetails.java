package com.insurance.onboarding.domain.policy;

import com.insurance.onboarding.domain.proposal.ApplicantDetails;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Immutable identity and contact snapshot
 * of the policyholder at policy issuance.
 */
public record PolicyholderDetails(
        String fullName,
        LocalDate dateOfBirth,
        String email,
        String phoneNumber,
        String address
) {

    public PolicyholderDetails {

        fullName = requireNonBlank(
                fullName,
                "Policyholder name"
        );

        Objects.requireNonNull(
                dateOfBirth,
                "Policyholder date of birth is required"
        );

        email = requireNonBlank(
                email,
                "Policyholder email"
        );

        phoneNumber = requireNonBlank(
                phoneNumber,
                "Policyholder phone number"
        );

        address = requireNonBlank(
                address,
                "Policyholder address"
        );
    }

    /**
     * Creates a policyholder snapshot from
     * previously validated applicant information.
     */
    public static PolicyholderDetails from(ApplicantDetails applicant) {

        Objects.requireNonNull(applicant);

        return new PolicyholderDetails(

                applicant.fullName(),
                applicant.dateOfBirth(),
                applicant.contactDetails().email(),
                applicant.contactDetails().phoneNumber(),
                applicant.address()
        );
    }

    private static String requireNonBlank(
            String value,
            String field
    ) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }

    /**
     * Prevents accidental logging of personal
     * policyholder information.
     */
    @Override
    public String toString() {
        return "PolicyholderDetails[REDACTED]";
    }
}