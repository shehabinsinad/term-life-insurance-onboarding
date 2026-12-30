package com.insurance.onboarding.domain.policy;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Applicant-facing business identifier of a policy.
 *
 * Policy numbers identify policies but do not
 * authorize access to policy information.
 */
public record PolicyNumber(String value) {

    private static final Pattern FORMAT =
            Pattern.compile("TL-[0-9]{4}-[0-9]{6,19}");

    public PolicyNumber {

        Objects.requireNonNull(value, "Policy number is required");

        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid policy number format");
        }

        int year = Integer.parseInt(value.substring(3, 7));
        long sequence;

        try {
            sequence = Long.parseLong(value.substring(8));

        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid policy number sequence");
        }

        if (year < 1 || sequence <= 0) {
            throw new IllegalArgumentException("Invalid policy number components");
        }

        /*
         * Enforce the canonical representation.
         * Additional leading zeros must not create
         * alternative forms of the same number.
         */
        String expected = format(year, sequence);

        if (!expected.equals(value)) {
            throw new IllegalArgumentException("Policy number is not in canonical format");
        }
    }

    public static PolicyNumber of(
            int issuanceYear,
            long sequence
    ) {

        if (issuanceYear < 1 || issuanceYear > 9999) {
            throw new IllegalArgumentException("Invalid policy issuance year");
        }

        if (sequence <= 0) {
            throw new IllegalArgumentException("Policy sequence must be positive");
        }
        return new PolicyNumber(format(issuanceYear, sequence));
    }

    public int issuanceYear() {
        return Integer.parseInt(value.substring(3, 7));
    }

    private static String format(int year, long sequence) {
        return String.format(
                Locale.ROOT,
                "TL-%04d-%06d",
                year,
                sequence
        );
    }
}