package com.insurance.onboarding.domain.pricing;

/**
 * Represents the number of premium installments
 * payable during one policy year.
 */
public enum PaymentFrequency {

    ANNUALLY(1),
    HALF_YEARLY(2),
    QUARTERLY(4),
    MONTHLY(12);

    private final int installmentsPerYear;

    PaymentFrequency(int installmentsPerYear) {
        this.installmentsPerYear = installmentsPerYear;
    }

    public int installmentsPerYear() {
        return installmentsPerYear;
    }
}