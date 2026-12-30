package com.insurance.onboarding.domain.proposal;

import java.time.LocalDate;
import java.util.Locale;

/**
 * Shared applicant input rules used by both raw-input validation
 * and strict domain value objects.
 */
public final class ApplicantInputRules {

    private ApplicantInputRules() {}

    public static String normalizeName(String name) {
        return name == null ? null : name.strip();
    }

    public static String normalizeEmail(String email) {
        return email == null
                ? null
                : email.strip().toLowerCase(Locale.ROOT);
    }

    public static String normalizePhone(String phone) {
        if (phone == null) {
            return null;
        }

        return phone.strip()
                .replaceAll("[\\s-]", "")
                .replaceFirst("^\\+91", "");
    }

    public static boolean isValidName(String name) {
        String normalized = normalizeName(name);

        return normalized != null
                && !normalized.isBlank()
                && normalized.length() <= 150;
    }

    public static boolean isValidEmail(String email) {
        String normalized = normalizeEmail(email);

        return normalized != null
                && normalized.length() <= 254
                && normalized.matches(
                "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }

    public static boolean isValidPhone(String phone) {
        String normalized = normalizePhone(phone);

        return normalized != null
                && normalized.matches("^[6-9][0-9]{9}$");
    }

    /**
     * Checks whether a date is usable as applicant identity
     * information, independently of insurance eligibility.
     */
    public static boolean isValidDateOfBirth(
            LocalDate dateOfBirth,
            LocalDate assessmentDate
    ) {

        return dateOfBirthError(dateOfBirth, assessmentDate) == null;
    }

    /**
     * Validates basic DOB input without applying product
     * entry-age eligibility limits.
     */
    public static String dateOfBirthError(
            LocalDate dateOfBirth,
            LocalDate assessmentDate
    ) {

        if (dateOfBirth == null) {
            return "Date of birth is required.";
        }

        if (dateOfBirth.getYear() < 1
                || dateOfBirth.getYear() > 9999) {

            return "Enter a valid date of birth.";
        }

        if (dateOfBirth.isAfter(assessmentDate)) {
            return "Date of birth cannot be in the future.";
        }

        return null;
    }
}