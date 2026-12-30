package com.insurance.onboarding.domain.proposal;

import java.math.BigDecimal;

/**
 * Coverage requested by the applicant, not yet approved
 * by the insurer.
 */
public record CoverageRequirements(
        BigDecimal sumAssured,
        Integer policyTerm,
        String paymentFrequency
) { }