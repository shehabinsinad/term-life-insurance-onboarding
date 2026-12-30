package com.insurance.onboarding.domain.policy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Contractual coverage period of an issued policy.
 *
 * Commencement is inclusive.
 * Maturity is the exclusive coverage boundary.
 */
public record PolicyPeriod(
        LocalDate commencementDate,
        LocalDate maturityDate,
        int policyTerm
) {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    public PolicyPeriod {

        Objects.requireNonNull(
                commencementDate,
                "Commencement date is required"
        );

        Objects.requireNonNull(
                maturityDate,
                "Maturity date is required"
        );

        if (policyTerm < 5 || policyTerm > 30) {
            throw new IllegalArgumentException(
                    "Policy term must be between 5 and 30 years"
            );
        }

        LocalDate expectedMaturity = commencementDate.plusYears(policyTerm);

        if (!expectedMaturity.equals(maturityDate)) {
            throw new IllegalArgumentException(
                    "Policy maturity date is inconsistent with term"
            );
        }
    }

    public static PolicyPeriod commencingOn(
            LocalDate commencementDate,
            int policyTerm
    ) {

        Objects.requireNonNull(commencementDate);

        return new PolicyPeriod(
                commencementDate,
                commencementDate.plusYears(policyTerm),
                policyTerm
        );
    }

    public static PolicyPeriod fromIssuance(
            Instant issuedAt,
            int policyTerm
    ) {

        Objects.requireNonNull(issuedAt);
        LocalDate commencementDate = issuedAt.atZone(BUSINESS_ZONE).toLocalDate();

        return commencingOn(commencementDate, policyTerm);
    }

    /**
     * Determines whether the supplied date falls
     * within the contractual coverage period.
     *
     * This is not a payment or claims eligibility check.
     */
    public boolean includes(LocalDate date) {
        Objects.requireNonNull(date);
        return !date.isBefore(commencementDate) && date.isBefore(maturityDate);
    }
}