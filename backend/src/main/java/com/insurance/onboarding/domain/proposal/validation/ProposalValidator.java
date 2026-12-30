package com.insurance.onboarding.domain.proposal.validation;

import com.insurance.onboarding.domain.proposal.*;
import com.insurance.onboarding.domain.proposal.risk
        .MedicalConditionCategory;
import com.insurance.onboarding.domain.proposal.risk
        .SeriousMedicalDeclaration;
import com.insurance.onboarding.domain.shared.Age;
import com.insurance.onboarding.domain.shared.Money;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.insurance.onboarding.domain.proposal.validation
        .TermLifeEligibilityRules.*;

/**
 * Evaluates insurance eligibility without modifying the proposal
 * or accessing external systems.
 *
 * Independent rules are evaluated together so the applicant
 * receives all actionable validation errors.
 */
public final class ProposalValidator {

    private static final Set<String> PAYMENT_FREQUENCIES =
            Set.of("MONTHLY", "QUARTERLY", "HALF_YEARLY", "ANNUALLY");

    private static final Set<String> GENDERS =
            Set.of("MALE", "FEMALE", "OTHER");

    public ValidationResult validate(
            ProposalDetails details,
            LocalDate assessmentDate
    ) {
        return validate(
                RawProposalInput.from(details),
                assessmentDate
        );
    }

    public ValidationResult validate(
            RawProposalInput details,
            LocalDate assessmentDate
    ) {
        List<ValidationError> errors = new ArrayList<>();

        validateMandatoryInformation(details, errors);

        Age age = validateAge(
                details.applicantDetails(),
                assessmentDate,
                errors
        );

        validateSumAssured(
                details.coverageRequirements(),
                errors
        );

        validatePolicyTerm(
                details.coverageRequirements(),
                age,
                errors
        );

        BodyMassIndex bmi = validateMeasurements(
                details.healthDeclaration(),
                errors
        );

        validateFinancialJustification(details, errors);

        validateSeriousDeclarations(
                details.seriousMedicalDeclaration(),
                errors
        );

        validateConsent(
                details.consentDeclaration(),
                errors
        );

        validateConsistency(details, errors);

        return new ValidationResult(errors, age, bmi);
    }

    // V1 — Sufficient information for insurance assessment.
    private void validateMandatoryInformation(
            RawProposalInput details,
            List<ValidationError> errors
    ) {
        RawProposalInput.RawApplicantDetails applicant = details.applicantDetails();
        CoverageRequirements cover = details.coverageRequirements();
        HealthDeclaration health = details.healthDeclaration();
        LifestyleDeclaration lifestyle = details.lifestyleDeclaration();

        if (!ApplicantInputRules.isValidName(applicant.fullName())) {
            addError(errors, "V1", "fullName",
                    "Enter a valid full name.");
        }

        if (!ApplicantInputRules.isValidEmail(applicant.email())) {
            addError(errors, "V1", "email",
                    "Enter a valid email address.");
        }

        if (!ApplicantInputRules.isValidPhone(applicant.phoneNumber())) {
            addError(errors, "V1", "phoneNumber",
                    "Enter a valid Indian mobile number.");
        }

        if (applicant.occupationCategory() == null) {
            addError(
                    errors,
                    "V1",
                    "occupationCategory",
                    "Select an occupation category."
            );
        }

        required(errors, "gender",
                applicant.gender(), "Gender");

        required(errors, "address",
                applicant.address(), "Address");

        required(errors, "occupation",
                applicant.occupation(), "Occupation");

        required(errors, "annualIncome",
                applicant.annualIncome(), "Annual income");

        required(errors, "sumAssured",
                cover.sumAssured(), "Sum assured");

        required(errors, "policyTerm",
                cover.policyTerm(), "Policy term");

        required(errors, "paymentFrequency",
                cover.paymentFrequency(), "Payment frequency");

        required(errors, "heightCm",
                health.heightCm(), "Height");

        required(errors, "weightKg",
                health.weightKg(), "Weight");

        required(errors, "smoker",
                health.smoker(), "Smoking declaration");

        required(errors, "consumesAlcohol",
                health.consumesAlcohol(), "Alcohol declaration");

        required(errors, "hasPreExistingConditions",
                health.hasPreExistingConditions(),
                "Pre-existing conditions declaration");

        required(errors, "hasFamilyHistory",
                health.hasFamilyHistory(),
                "Family history declaration");

        required(errors, "takesMedication",
                health.takesMedication(),
                "Medication declaration");

        required(errors, "hasHazardousHobbies",
                lifestyle.hasHazardousHobbies(),
                "Hazardous hobbies declaration");

        required(errors, "travelsToHighRiskCountries",
                lifestyle.travelsToHighRiskCountries(),
                "High-risk travel declaration");

        required(errors, "existingLifeCover",
                lifestyle.existingLifeCover(),
                "Existing life cover");

        if (hasText(applicant.gender()) &&
                !GENDERS.contains(applicant.gender())) {

            addError(errors, "V1", "gender",
                    "Select a valid gender option.");
        }

        if (hasText(cover.paymentFrequency()) &&
                !PAYMENT_FREQUENCIES.contains(
                        cover.paymentFrequency())) {

            addError(errors, "V1", "paymentFrequency",
                    "Select a valid payment frequency.");
        }

    }

    // V2 — Applicant must meet product entry-age limits.
    private Age validateAge(
            RawProposalInput.RawApplicantDetails applicant,
            LocalDate assessmentDate,
            List<ValidationError> errors
    ) {

        LocalDate dateOfBirth = applicant.dateOfBirth();

        String inputError =
                ApplicantInputRules.dateOfBirthError(
                        dateOfBirth,
                        assessmentDate
                );

        if (inputError != null) {
            addError(
                    errors,
                    "V1",
                    "dateOfBirth",
                    inputError
            );

            return null;
        }

        Age age = Age.calculate(
                dateOfBirth,
                assessmentDate
        );

        if (!age.isBetween(
                MIN_ENTRY_AGE,
                MAX_ENTRY_AGE
        )) {

            addError(
                    errors,
                    "V2",
                    "dateOfBirth",
                    "Applicant age must be between 18 and 65."
            );
        }

        return age;
    }

    // V3 — Requested coverage must satisfy product limits.
    private void validateSumAssured(
            CoverageRequirements cover,
            List<ValidationError> errors
    ) {
        BigDecimal amount = cover.sumAssured();

        if (amount != null &&
                !isWithin(amount, MIN_SUM_ASSURED, MAX_SUM_ASSURED)) {

            addError(errors, "V3", "sumAssured",
                    "Sum assured must be between ₹50,000 and ₹20,00,000.");
        }
    }

    // V4 — Restrict coverage duration and maturity age.
    private void validatePolicyTerm(
            CoverageRequirements cover,
            Age age,
            List<ValidationError> errors
    ) {
        Integer term = cover.policyTerm();

        if (term == null) {
            return;
        }

        if (term < MIN_POLICY_TERM || term > MAX_POLICY_TERM) {
            addError(errors, "V4", "policyTerm",
                    "Policy term must be between 5 and 30 years.");
        }

        if (age != null && term > 0 &&
                (long) age.years() + term > MAX_MATURITY_AGE) {

            addError(errors, "V4", "policyTerm",
                    "Applicant age at policy maturity must not exceed 75.");
        }
    }

    // V5 — Ensure measurements are usable for risk assessment.
    // V5 — Ensure measurements are usable for risk assessment.
    private BodyMassIndex validateMeasurements(
            HealthDeclaration health,
            List<ValidationError> errors
    ) {

        BigDecimal height = health.heightCm();
        BigDecimal weight = health.weightKg();

        boolean validHeight = height != null
                && isWithin(
                height,
                MIN_HEIGHT_CM,
                MAX_HEIGHT_CM
        );

        boolean validWeight = weight != null
                && isWithin(
                weight,
                MIN_WEIGHT_KG,
                MAX_WEIGHT_KG
        );

        if (height != null && !validHeight) {
            addError(
                    errors,
                    "V5",
                    "heightCm",
                    "Height must be between 100 and 250 cm."
            );
        }

        if (weight != null && !validWeight) {
            addError(
                    errors,
                    "V5",
                    "weightKg",
                    "Weight must be between 25 and 350 kg."
            );
        }

        // BMI requires both measurements to be usable.
        if (!validHeight || !validWeight) {
            return null;
        }

        BodyMassIndex bmi = BodyMassIndex.calculate(height, weight);
        BigDecimal heightMetres = height.movePointLeft(2);
        BigDecimal heightSquared = heightMetres.multiply(heightMetres);

        // Check the exact ratio before rounding.
        boolean belowMinimum = weight.compareTo(
                MIN_BMI.multiply(heightSquared)) < 0;

        boolean aboveMaximum = weight.compareTo(
                MAX_BMI.multiply(heightSquared)) > 0;

        if (belowMinimum || aboveMaximum) {
            addError(
                    errors,
                    "V5",
                    "bodyMassIndex",
                    "Calculated BMI must be between 12 and 60."
            );
        }
        return bmi;
    }

    // V6 — Total insured amount must be financially justified.
    private void validateFinancialJustification(
            RawProposalInput details,
            List<ValidationError> errors
    ) {
        BigDecimal income =
                details.applicantDetails().annualIncome();

        BigDecimal requestedCover =
                details.coverageRequirements().sumAssured();

        BigDecimal existingCover =
                details.lifestyleDeclaration().existingLifeCover();

        if (income != null && income.signum() <= 0) {
            addError(errors, "V6", "annualIncome",
                    "Annual income must be greater than zero.");
        }

        if (existingCover != null && existingCover.signum() < 0) {
            addError(errors, "V6", "existingLifeCover",
                    "Existing life cover cannot be negative.");
        }

        // Do not perform dependent calculations on unusable data.
        if (income == null || income.signum() <= 0 ||
                requestedCover == null || requestedCover.signum() <= 0 ||
                existingCover == null || existingCover.signum() < 0) {
            return;
        }

        SumAssured requested = SumAssured.of(requestedCover);

        Money totalCover = requested.value()
                .add(new Money(existingCover));

        Money maximumCover = new Money(income)
                .multiply(MAX_INCOME_MULTIPLIER);

        if (totalCover.isGreaterThan(maximumCover)) {
            addError(errors, "V6", "sumAssured",
                    "Total life cover cannot exceed 20 times annual income.");
        }
    }

    // V8 — Explicit authorization is required for assessment.
    private void validateConsent(
            ConsentDeclaration consent,
            List<ValidationError> errors
    ) {
        if (!Boolean.TRUE.equals(consent.informationIsTrue())) {
            addError(errors, "V8", "informationIsTrue",
                    "You must confirm that the information is true.");
        }

        if (!Boolean.TRUE.equals(
                consent.automatedAssessmentConsent())) {

            addError(errors, "V8", "automatedAssessmentConsent",
                    "You must consent to automated assessment.");
        }
    }

    // V9 — Contradictory declarations undermine risk assessment.
    private void validateConsistency(
            RawProposalInput details,
            List<ValidationError> errors
    ) {
        LifestyleDeclaration lifestyle = details.lifestyleDeclaration();
        HealthDeclaration health =
                details.healthDeclaration();

        validateMedicalCategories(
                health.hasPreExistingConditions(),
                health.conditionCategories(),
                health.preExistingConditions(),
                "conditionCategories",
                "preExistingConditions",
                errors
        );

        validateMedicalCategories(
                health.hasFamilyHistory(),
                health.familyHistoryCategories(),
                health.familyHistory(),
                "familyHistoryCategories",
                "familyHistory",
                errors
        );

        validateSeriousDeclarationConsistency(
                details.healthDeclaration(),
                details.seriousMedicalDeclaration(),
                errors
        );

        validateDeclaration(
                health.takesMedication(),
                health.medicationDetails(),
                "medicationDetails",
                "Medication",
                errors
        );

        validateDeclaration(
                lifestyle.hasHazardousHobbies(),
                lifestyle.hazardousHobbies(),
                "hazardousHobbies",
                "Hazardous hobbies",
                errors
        );

        validateDeclaration(
                lifestyle.travelsToHighRiskCountries(),
                lifestyle.travelDetails(),
                "travelDetails",
                "High-risk travel",
                errors
        );
    }

    private void validateDeclaration(
            Boolean answer,
            String description,
            String field,
            String label,
            List<ValidationError> errors
    ) {
        if (Boolean.TRUE.equals(answer) &&
                !hasText(description)) {

            addError(errors, "V1", field,
                    label + " details are required.");
        }

        if (!Boolean.TRUE.equals(answer) && hasText(description)) {

            addError(errors, "V9", field,
                    label + " details require an explicit Yes declaration.");
        }
    }

    private void required(
            List<ValidationError> errors,
            String field,
            Object value,
            String label
    ) {
        if (value == null || (value instanceof String text && text.isBlank())) {
            addError(errors, "V1", field, label + " is required.");
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private boolean isWithin(
            BigDecimal value,
            BigDecimal minimum,
            BigDecimal maximum
    ) {
        return value.compareTo(minimum) >= 0 && value.compareTo(maximum) <= 0;
    }

    private void addError(
            List<ValidationError> errors,
            String ruleCode,
            String field,
            String message
    ) {
        errors.add(new ValidationError(ruleCode, field, message));
    }

    private void validateSeriousDeclarations(
            SeriousMedicalDeclaration declaration,
            List<ValidationError> errors
    ) {

        requireSeriousAnswer(
                declaration.terminalIllness(),
                "terminalIllness",
                "current terminal illness",
                errors
        );

        requireSeriousAnswer(
                declaration.recentCancer(),
                "recentCancer",
                "cancer within the last 24 months",
                errors
        );

        requireSeriousAnswer(
                declaration.recentHeartAttack(),
                "recentHeartAttack",
                "heart attack within the last 24 months",
                errors
        );

        requireSeriousAnswer(
                declaration.recentStroke(),
                "recentStroke",
                "stroke within the last 24 months",
                errors
        );

        requireSeriousAnswer(
                declaration.endStageOrganFailure(),
                "endStageOrganFailure",
                "current end-stage organ failure",
                errors
        );
    }

    private void requireSeriousAnswer(
            Boolean answer,
            String field,
            String description,
            List<ValidationError> errors
    ) {

        if (answer == null) {

            addError(
                    errors,
                    "V1",
                    "seriousMedicalDeclaration." + field,
                    "Select Yes or No for " + description + "."
            );
        }
    }

    private void validateMedicalCategories(
            Boolean answer,
            Set<MedicalConditionCategory> categories,
            String description,
            String categoryField,
            String descriptionField,
            List<ValidationError> errors
    ) {

        String subject = switch (categoryField) {
            case "conditionCategories" ->
                    "pre-existing medical conditions";

            case "familyHistoryCategories" ->
                    "family medical history";

            default -> "medical information";
        };

        boolean hasDescription = description != null && !description.isBlank();

        if (Boolean.TRUE.equals(answer)) {

            if (categories.isEmpty()) {
                addError(
                        errors,
                        "V1",
                        categoryField,
                        "Select at least one category for " + subject + "."
                );
            }

            if (categories.contains(MedicalConditionCategory.OTHER)
                    && !hasDescription) {
                addError(
                        errors,
                        "V1",
                        descriptionField,
                        "Provide details for the Other category in "
                                + subject + "."
                );
            }
        }

        if (!Boolean.TRUE.equals(answer)) {

            if (!categories.isEmpty()) {
                addError(
                        errors,
                        "V9",
                        categoryField,
                        "Selected categories for " + subject
                                + " require an explicit Yes declaration."
                );
            }

            if (hasDescription) {
                addError(
                        errors,
                        "V9",
                        descriptionField,
                        "Provided details for " + subject
                                + " require an explicit Yes declaration."
                );
            }
        }
    }

    private void validateSeriousDeclarationConsistency(
            HealthDeclaration health,
            SeriousMedicalDeclaration serious,
            List<ValidationError> errors
    ) {

        if (!serious.declaredConditions().isEmpty()
                && Boolean.FALSE.equals(
                health.hasPreExistingConditions())) {

            addError(
                    errors,
                    "V9",
                    "hasPreExistingConditions",
                    "Serious medical declarations contradict "
                            + "the absence of pre-existing conditions."
            );
        }

        if (Boolean.TRUE.equals(serious.recentCancer())
                && !health.conditionCategories().contains(
                MedicalConditionCategory.CANCER_HISTORY)) {

            addError(
                    errors,
                    "V9",
                    "conditionCategories",
                    "Select Cancer History when recent cancer "
                            + "has been declared."
            );
        }

        boolean recentCardiovascularEvent = Boolean.TRUE.equals(serious.recentHeartAttack())
                || Boolean.TRUE.equals(serious.recentStroke());

        if (recentCardiovascularEvent
                && !health.conditionCategories().contains(
                MedicalConditionCategory.CARDIOVASCULAR)) {

            addError(
                    errors,
                    "V9",
                    "conditionCategories",
                    "Select Cardiovascular Conditions when a "
                            + "recent heart attack or stroke "
                            + "has been declared."
            );
        }
    }
}