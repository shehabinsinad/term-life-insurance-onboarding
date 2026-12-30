package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.proposal.risk.MedicalConditionCategory;
import com.insurance.onboarding.domain.proposal.risk.OccupationCategory;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Set;

import static com.insurance.onboarding.domain.proposal.validation.TermLifeEligibilityRules.*;

/**
 * Approved application-layer input for ML risk estimation.
 *
 * Contains only features supported by ML feature schema 2.0.
 * Does not contain applicant identifiers or free-text data.
 */
public record MlRiskFeatures(

        int age,
        BigDecimal bmi,
        boolean smoker,
        boolean consumesAlcohol,
        Set<MedicalConditionCategory> medicalConditions,
        Set<MedicalConditionCategory> familyHistory,
        boolean takesMedication,
        OccupationCategory occupationCategory,
        boolean hazardousActivities,
        boolean highRiskTravel,
        BigDecimal sumAssured,
        BigDecimal coverToIncomeRatio
) {

    public MlRiskFeatures {

        if (age < MIN_ENTRY_AGE || age > MAX_ENTRY_AGE) {
            throw new IllegalArgumentException(
                    "ML entry age is outside supported limits"
            );
        }

        requireWithin(bmi, MIN_BMI, MAX_BMI, "BMI");

        requireWithin(
                sumAssured,
                MIN_SUM_ASSURED,
                MAX_SUM_ASSURED,
                "Sum assured"
        );

        Objects.requireNonNull(
                coverToIncomeRatio,
                "Cover-to-income ratio is required"
        );

        if (coverToIncomeRatio.signum() <= 0
                || coverToIncomeRatio.compareTo(
                MAX_INCOME_MULTIPLIER
        ) > 0) {

            throw new IllegalArgumentException(
                    "ML cover-to-income ratio is outside supported limits"
            );
        }

        medicalConditions = Set.copyOf(
                Objects.requireNonNull(
                        medicalConditions,
                        "Medical condition categories are required"
                )
        );

        familyHistory = Set.copyOf(
                Objects.requireNonNull(
                        familyHistory,
                        "Family history categories are required"
                )
        );

        Objects.requireNonNull(
                occupationCategory,
                "Occupation category is required"
        );
    }

    private static void requireWithin(
            BigDecimal value,
            BigDecimal minimum,
            BigDecimal maximum,
            String feature
    ) {

        Objects.requireNonNull(
                value,
                feature + " is required"
        );

        if (value.compareTo(minimum) < 0 || value.compareTo(maximum) > 0) {

            throw new IllegalArgumentException(
                    feature + " is outside supported ML limits"
            );
        }
    }

    /**
     * Prevent accidental exposure of sensitive risk features
     * through ordinary object string formatting.
     */
    @Override
    public String toString() {
        return "MlRiskFeatures[redacted]";
    }
}