package com.insurance.onboarding.application.view;



import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Applicant-facing summary of an issued policy.
 *
 * Internal aggregate identifiers and underwriting
 * evidence are deliberately excluded.
 */
public record ApplicantPolicyView(
        String policyNumber,
        BigDecimal sumAssured,
        int policyTerm,
        int entryAge,
        LocalDate commencementDate,
        LocalDate maturityDate,
        Instant issuedAt,
        ApplicantPremiumView premium,
        List<ApplicantCoverageExclusionView> exclusions
) {

    public ApplicantPolicyView {

        if (policyNumber == null || policyNumber.isBlank()) {
            throw new IllegalArgumentException(
                    "Policy number is required"
            );
        }

        Objects.requireNonNull(
                sumAssured,
                "Sum assured is required"
        );

        Objects.requireNonNull(
                commencementDate,
                "Commencement date is required"
        );

        Objects.requireNonNull(
                maturityDate,
                "Maturity date is required"
        );

        Objects.requireNonNull(
                issuedAt,
                "Issuance timestamp is required"
        );

        Objects.requireNonNull(
                premium,
                "Premium information is required"
        );

        exclusions = List.copyOf(
                Objects.requireNonNull(exclusions)
        );

        if (sumAssured.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Sum assured must be positive"
            );
        }

        if (policyTerm <= 0) {

            throw new IllegalArgumentException(
                    "Policy term must be positive"
            );
        }

        if (entryAge <= 0) {

            throw new IllegalArgumentException(
                    "Entry age must be positive"
            );
        }

        if (!commencementDate.plusYears(policyTerm)
                .equals(maturityDate)) {

            throw new IllegalArgumentException(
                    "Policy coverage period is inconsistent"
            );
        }
    }

    @Override
    public String toString() {
        return "ApplicantPolicyView[REDACTED]";
    }
}