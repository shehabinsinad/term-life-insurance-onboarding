package com.insurance.onboarding.application.view;

import com.insurance.onboarding.domain.underwriting.RiskFactor;

import java.util.List;
import java.util.Objects;

/**
 * Translates persisted model explanations into
 * understandable applicant-facing descriptions.
 *
 * Raw feature contributions are not disclosed.
 */
public class ApplicantRiskFactorMapper {

    public List<ApplicantRiskFactorView> map(List<RiskFactor> factors) {

        Objects.requireNonNull(factors);

        return factors.stream()
                .filter(factor -> factor.contribution().signum() != 0)
                .map(this::mapFactor)
                .toList();
    }

    private ApplicantRiskFactorView mapFactor(RiskFactor factor) {

        String label = resolveLabel(factor.feature());

        RiskFactorDirection direction =
                factor.contribution().signum() > 0

                        ? RiskFactorDirection
                        .INCREASES_ESTIMATED_RISK

                        : RiskFactorDirection
                        .DECREASES_ESTIMATED_RISK;

        String description =
                direction == RiskFactorDirection
                        .INCREASES_ESTIMATED_RISK

                        ? label + " contributed towards a higher "
                        + "estimated risk in the automated assessment."

                        : label + " contributed towards a lower "
                        + "estimated risk in the automated assessment.";

        return new ApplicantRiskFactorView(
                label,
                description,
                direction
        );
    }

    private String resolveLabel(String feature) {

        return switch (feature) {
            case "age" -> "Age";
            case "bmi" -> "Body mass index";
            case "smoker" -> "Smoking declaration";
            case "consumes_alcohol" -> "Alcohol consumption declaration";
            case "medical_conditions" -> "Declared medical conditions";
            case "family_history" -> "Family medical history";
            case "takes_medication" -> "Medication declaration";
            case "occupation_category" -> "Occupation category";
            case "hazardous_activities" -> "Hazardous activities";
            case "high_risk_travel" -> "High-risk travel";
            case "sum_assured" -> "Requested life cover";
            case "cover_to_income_ratio" -> "Coverage relative to income";
            default -> throw new IllegalStateException(
                            "Unsupported underwriting explanation feature"
                    );
        };
    }
}