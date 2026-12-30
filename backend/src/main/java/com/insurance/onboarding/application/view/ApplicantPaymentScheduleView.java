package com.insurance.onboarding.application.view;

import com.insurance.onboarding.domain.pricing.PaymentFrequency;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Installment amounts for the selected premium
 * payment frequency.
 */
public record ApplicantPaymentScheduleView(
        PaymentFrequency frequency,
        int installmentsPerYear,
        BigDecimal regularInstallment,
        BigDecimal finalInstallment
) {

    public ApplicantPaymentScheduleView {

        Objects.requireNonNull(frequency);
        Objects.requireNonNull(regularInstallment);
        Objects.requireNonNull(finalInstallment);

        if (installmentsPerYear != frequency.installmentsPerYear()) {
            throw new IllegalArgumentException(
                    "Invalid installment count"
            );
        }

        if (regularInstallment.signum() <= 0
                || finalInstallment.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Installment amounts must be positive"
            );
        }
    }
}