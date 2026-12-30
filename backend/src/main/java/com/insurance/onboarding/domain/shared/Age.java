package com.insurance.onboarding.domain.shared;

import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;

/**
 * Represents completed years of age on an assessment date.
 */
public record Age(int years) {

    public Age {
        if (years < 0) {
            throw new IllegalArgumentException("Age cannot be negative");
        }
    }

    public static Age calculate(
            LocalDate dateOfBirth,
            LocalDate assessmentDate
    ) {
        Objects.requireNonNull(dateOfBirth);
        Objects.requireNonNull(assessmentDate);

        if (dateOfBirth.isAfter(assessmentDate)) {
            throw new IllegalArgumentException("Date of birth cannot be in the future");
        }

        return new Age(Period.between(
                dateOfBirth,
                assessmentDate
            ).getYears()
        );
    }

    public Age afterYears(int additionalYears) {
        if (additionalYears < 0) {
            throw new IllegalArgumentException("Additional years cannot be negative");
        }

        return new Age(Math.addExact(years, additionalYears));
    }

    public boolean isBetween(int minimum, int maximum) {
        return years >= minimum && years <= maximum;
    }
}