package com.insurance.onboarding.infrastructure.persistence.policy;

import com.insurance.onboarding.domain.policy.PolicyholderDetails;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Versioned persistence representation of the
 * policyholder's identity and contact snapshot.
 */
record PolicyholderDetailsJson(
        int schemaVersion,
        String fullName,
        LocalDate dateOfBirth,
        String email,
        String phoneNumber,
        String address
) {

    private static final int CURRENT_SCHEMA_VERSION = 1;

    static PolicyholderDetailsJson from(PolicyholderDetails details) {

        Objects.requireNonNull(details);

        return new PolicyholderDetailsJson(
                CURRENT_SCHEMA_VERSION,
                details.fullName(),
                details.dateOfBirth(),
                details.email(),
                details.phoneNumber(),
                details.address()
        );
    }

    PolicyholderDetails toDomain() {

        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw new IllegalStateException(
                    "Unsupported policyholder snapshot schema"
            );
        }

        return new PolicyholderDetails(
                fullName,
                dateOfBirth,
                email,
                phoneNumber,
                address
        );
    }

    @Override
    public String toString() {
        return "PolicyholderDetailsJson[REDACTED]";
    }
}