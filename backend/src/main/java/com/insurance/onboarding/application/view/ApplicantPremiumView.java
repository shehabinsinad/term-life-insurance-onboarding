package com.insurance.onboarding.application.view;

import com.insurance.onboarding.domain.pricing.PremiumBreakdown;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Applicant-facing premium breakdown.
 *
 * Values come directly from persisted offer or policy terms.
 */
public record ApplicantPremiumView(
        String currency,
        BigDecimal standardAnnualPremium,
        int loadingPercentage,
        BigDecimal loadingAmount,
        BigDecimal annualPremium,
        ApplicantPaymentScheduleView paymentSchedule
) {

    public static ApplicantPremiumView from(PremiumBreakdown premium) {
        var schedule = premium.paymentSchedule();
        var frequency = schedule.frequency();
        var paymentSchedule = new ApplicantPaymentScheduleView(
                frequency,
                frequency.installmentsPerYear(),
                schedule.regularInstallment().amount(),
                schedule.finalInstallment().amount()
        );

        return new ApplicantPremiumView(
                "INR",
                premium.standardAnnualPremium().amount(),
                premium.loading().percentage(),
                premium.loadingAmount().amount(),
                premium.annualPremium().amount(),
                paymentSchedule
        );
    }

    public ApplicantPremiumView {

        Objects.requireNonNull(currency);
        Objects.requireNonNull(standardAnnualPremium);
        Objects.requireNonNull(loadingAmount);
        Objects.requireNonNull(annualPremium);
        Objects.requireNonNull(paymentSchedule);

        if (!"INR".equals(currency)) {
            throw new IllegalArgumentException(
                    "Unsupported premium currency"
            );
        }

        if (standardAnnualPremium.signum() <= 0
                || annualPremium.signum() <= 0
                || loadingAmount.signum() < 0) {

            throw new IllegalArgumentException(
                    "Invalid premium amounts"
            );
        }

        if (loadingPercentage < 0 || loadingPercentage > 100) {
            throw new IllegalArgumentException(
                    "Invalid premium loading percentage"
            );
        }

        if (standardAnnualPremium
                .add(loadingAmount)
                .compareTo(annualPremium) != 0) {

            throw new IllegalArgumentException(
                    "Premium breakdown is inconsistent"
            );
        }

        BigDecimal scheduledAnnualPremium =
                paymentSchedule.regularInstallment()
                        .multiply(BigDecimal.valueOf(paymentSchedule.installmentsPerYear() - 1L))
                        .add(paymentSchedule.finalInstallment());

        if (scheduledAnnualPremium.compareTo(annualPremium) != 0) {
            throw new IllegalArgumentException(
                    "Payment schedule is inconsistent"
            );
        }
    }
}
