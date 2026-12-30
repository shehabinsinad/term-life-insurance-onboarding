package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.proposal.*;
import com.insurance.onboarding.domain.proposal.risk.CoverToIncomeRatio;
import com.insurance.onboarding.domain.proposal.risk.MedicalConditionCategory;
import com.insurance.onboarding.domain.shared.Age;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;

/**
 * Maps validated proposal information to the approved
 * risk estimation feature contract.
 *
 * This component performs no HTTP communication and
 * does not determine underwriting outcomes.
 */
@Component
public final class MlRiskFeatureMapper {

    /**
     * Preconditions:
     * - Proposal business validation has passed.
     * - Mandatory medical referral has been evaluated.
     * - No mandatory referral condition is present.
     * - Assessment date belongs to the validated submission.
     */
    public MlRiskFeatures map(
            ProposalDetails details,
            LocalDate assessmentDate
    ) {

        Objects.requireNonNull(
                details,
                "Proposal details are required"
        );

        Objects.requireNonNull(
                assessmentDate,
                "Submission assessment date is required"
        );

        verifySeriousDeclarations(details);

        ApplicantDetails applicant = details.applicantDetails();

        CoverageRequirements coverage = details.coverageRequirements();

        HealthDeclaration health = details.healthDeclaration();

        LifestyleDeclaration lifestyle = details.lifestyleDeclaration();

        Age age = Age.calculate(
                applicant.dateOfBirth(),
                assessmentDate
        );

        BodyMassIndex bmi =
                BodyMassIndex.calculateForRiskAssessment(
                        health.heightCm(),
                        health.weightKg()
                );

        CoverToIncomeRatio coverRatio =
                CoverToIncomeRatio.calculate(
                        coverage.sumAssured(),
                        lifestyle.existingLifeCover(),
                        applicant.annualIncome()
                );

        Set<MedicalConditionCategory> medicalConditions =
                mapCategories(
                        health.hasPreExistingConditions(),
                        health.conditionCategories()
                );

        Set<MedicalConditionCategory> familyHistory =
                mapCategories(
                        health.hasFamilyHistory(),
                        health.familyHistoryCategories()
                );

        return new MlRiskFeatures(
                age.years(),
                bmi.value(),

                requiredBoolean(health.smoker()),
                requiredBoolean(health.consumesAlcohol()),

                medicalConditions,
                familyHistory,

                requiredBoolean(health.takesMedication()),

                applicant.occupationCategory(),

                requiredBoolean(lifestyle.hasHazardousHobbies()),
                requiredBoolean(lifestyle.travelsToHighRiskCountries()),

                coverage.sumAssured(),
                coverRatio.value()
        );
    }

    private boolean requiredBoolean(Boolean value) {

        if (value == null) {
            throw new IllegalArgumentException(
                    "Required ML feature declaration is missing"
            );
        }
        return value;
    }

    private Set<MedicalConditionCategory> mapCategories(
            Boolean declared,
            Set<MedicalConditionCategory> categories
    ) {

        boolean answeredYes = requiredBoolean(declared);

        Objects.requireNonNull(
                categories,
                "Medical categories are required"
        );

        if (answeredYes == categories.isEmpty()) {
            throw new IllegalArgumentException(
                    "Medical categories contradict declaration"
            );
        }
        return Set.copyOf(categories);
    }

    /**
     * Defensive safeguard against invoking AI for an
     * incomplete or mandatory-referral declaration.
     *
     * The actual referral decision remains the responsibility
     * of MandatoryMedicalReferralPolicy.
     */
    private void verifySeriousDeclarations(ProposalDetails details) {

        var serious = details.seriousMedicalDeclaration();

        if (!serious.isComplete()) {
            throw new IllegalArgumentException(
                    "Serious medical declarations are incomplete"
            );
        }

        if (!serious.declaredConditions().isEmpty()) {
            throw new IllegalArgumentException(
                    "Mandatory referral proposals cannot be mapped to ML"
            );
        }
    }
}