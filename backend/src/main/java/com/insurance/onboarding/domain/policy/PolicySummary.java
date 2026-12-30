package com.insurance.onboarding.domain.policy;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A list projection of issued terms, without identity or underwriting data. */
public record PolicySummary(
        String policyNumber,
        BigDecimal sumAssured,
        int policyTerm,
        BigDecimal annualPremium,
        String paymentFrequency,
        LocalDate commencementDate
) {}
