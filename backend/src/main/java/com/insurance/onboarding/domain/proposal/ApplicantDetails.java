package com.insurance.onboarding.domain.proposal;

import com.insurance.onboarding.domain.proposal.risk
        .OccupationCategory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record ApplicantDetails(
        String fullName,
        ContactDetails contactDetails,
        LocalDate dateOfBirth,
        String gender,
        String address,
        String occupation,
        OccupationCategory occupationCategory,
        BigDecimal annualIncome
) {

    public ApplicantDetails {

        if (!ApplicantInputRules.isValidName(fullName)) {
            throw new IllegalArgumentException("Enter a valid full name.");
        }

        fullName = ApplicantInputRules.normalizeName(fullName);

        Objects.requireNonNull(
                contactDetails,
                "Contact details are required"
        );
    }

    public ApplicantDetails(
            String fullName,
            ContactDetails contactDetails
    ) {
        this(
                fullName,
                contactDetails,
                null,
                null,
                null,
                null,
                null,
                null
        );
    }
}