package com.insurance.onboarding.domain.proposal.validation;

import java.math.BigDecimal;

/**
 * Eligibility parameters for our term life product.
 * These are product rules, not universal insurance rules.
 */
public final class TermLifeEligibilityRules {

    private TermLifeEligibilityRules() {}

    public static final int MIN_ENTRY_AGE = 18;
    public static final int MAX_ENTRY_AGE = 65;

    public static final int MIN_POLICY_TERM = 5;
    public static final int MAX_POLICY_TERM = 30;

    public static final int MAX_MATURITY_AGE = 75;

    public static final BigDecimal MIN_SUM_ASSURED =
            new BigDecimal("50000");

    public static final BigDecimal MAX_SUM_ASSURED =
            new BigDecimal("2000000");

    public static final BigDecimal MAX_INCOME_MULTIPLIER =
            new BigDecimal("20");

    public static final BigDecimal MIN_HEIGHT_CM =
            new BigDecimal("100");

    public static final BigDecimal MAX_HEIGHT_CM =
            new BigDecimal("250");

    public static final BigDecimal MIN_WEIGHT_KG =
            new BigDecimal("25");

    public static final BigDecimal MAX_WEIGHT_KG =
            new BigDecimal("350");

    public static final BigDecimal MIN_BMI =
            new BigDecimal("12");

    public static final BigDecimal MAX_BMI =
            new BigDecimal("60");
}