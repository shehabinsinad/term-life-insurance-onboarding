package com.insurance.onboarding.domain.pricing;

import com.insurance.onboarding.domain.shared.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Represents the premium installment amounts
 * payable during one policy year.
 *
 * This is a pricing schedule, not a payment
 * collection or billing schedule.
 */
public record PaymentSchedule(
        PaymentFrequency frequency,
        Money regularInstallment,
        Money finalInstallment
) {

    public PaymentSchedule {

        Objects.requireNonNull(frequency);
        Objects.requireNonNull(regularInstallment);
        Objects.requireNonNull(finalInstallment);

        if (frequency == PaymentFrequency.ANNUALLY
                && !regularInstallment.equals(finalInstallment)) {

            throw new IllegalArgumentException(
                    "Annual payment must contain one consistent amount."
            );
        }
    }

    public static PaymentSchedule from(
            Money annualPremium,
            PaymentFrequency frequency
    ) {

        Objects.requireNonNull(annualPremium);
        Objects.requireNonNull(frequency);

        BigDecimal annual = annualPremium.amount()
                .setScale(2, RoundingMode.UNNECESSARY);

        int count = frequency.installmentsPerYear();

        BigDecimal regular = annual.divide(
                BigDecimal.valueOf(count),
                2,
                RoundingMode.HALF_UP
        );

        BigDecimal finalAmount = annual.subtract(
                regular.multiply(BigDecimal.valueOf(count - 1L))
        );

        return new PaymentSchedule(
                frequency,
                new Money(regular),
                new Money(finalAmount)
        );
    }

    public int installmentCount() {
        return frequency.installmentsPerYear();
    }

    public Money annualTotal() {

        BigDecimal regularTotal = regularInstallment.amount().multiply(
                BigDecimal.valueOf(installmentCount() - 1L)
        );

        return new Money(regularTotal.add(finalInstallment.amount())
        );
    }
}