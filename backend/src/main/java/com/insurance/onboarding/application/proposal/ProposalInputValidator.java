package com.insurance.onboarding.application.proposal;

import com.insurance.onboarding.domain.proposal.*;
import com.insurance.onboarding.domain.proposal.validation.RawProposalInput;
import com.insurance.onboarding.domain.proposal.validation.ValidationError;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Protects proposal persistence from oversized or
 * unsupported input independently of insurance eligibility.
 */
final class ProposalInputValidator {

    static final String ERROR_CODE = "INPUT_FORMAT";

    private static final BigDecimal MAX_NUMERIC_VALUE =
            new BigDecimal("999999999999");

    private ProposalInputValidator() {}

    /**
     * Draft saving requires usable identification and
     * representable input, but not full business eligibility.
     */
    static void validate(ProposalDetails details) {

        LocalDate dateOfBirth = details.applicantDetails().dateOfBirth();
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));

        String dateError =
                ApplicantInputRules.dateOfBirthError(
                        dateOfBirth,
                        today
                );

        if (dateError != null) {
            throw new IllegalArgumentException(dateError);
        }

        List<ValidationError> errors =
                collectErrors(RawProposalInput.from(details));

        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(
                    errors.getFirst().message()
            );
        }
    }

    /**
     * Submission collects storage-format errors together
     * with independent business validation errors.
     */
    static List<ValidationError> collectErrors(
            RawProposalInput input
    ) {
        List<ValidationError> errors = new ArrayList<>();
        var applicant = input.applicantDetails();

        CoverageRequirements cover = input.coverageRequirements();
        HealthDeclaration health = input.healthDeclaration();
        LifestyleDeclaration lifestyle = input.lifestyleDeclaration();

        checkLength(errors, applicant.gender(),
                30, "gender", "Gender");

        checkLength(errors, applicant.address(),
                1000, "address", "Address");

        checkLength(errors, applicant.occupation(),
                150, "occupation", "Occupation");

        checkLength(errors, cover.paymentFrequency(),
                30, "paymentFrequency", "Payment frequency");

        checkLength(errors, health.preExistingConditions(),
                2000, "preExistingConditions",
                "Pre-existing conditions");

        checkLength(errors, health.familyHistory(),
                2000, "familyHistory", "Family history");

        checkLength(errors, health.medicationDetails(),
                2000, "medicationDetails", "Medication details");

        checkLength(errors, lifestyle.hazardousHobbies(),
                2000, "hazardousHobbies", "Hazardous hobbies");

        checkLength(errors, lifestyle.travelDetails(),
                2000, "travelDetails", "Travel details");

        checkNumber(errors, applicant.annualIncome(),
                "annualIncome", "Annual income");

        checkNumber(errors, cover.sumAssured(),
                "sumAssured", "Sum assured");

        checkNumber(errors, health.heightCm(),
                "heightCm", "Height");

        checkNumber(errors, health.weightKg(),
                "weightKg", "Weight");

        checkNumber(errors, lifestyle.existingLifeCover(),
                "existingLifeCover", "Existing life cover");

        return List.copyOf(errors);
    }

    private static void checkLength(
            List<ValidationError> errors,
            String value,
            int maximum,
            String field,
            String label
    ) {

        if (value != null && value.length() > maximum) {
            errors.add(new ValidationError(
                    ERROR_CODE,
                    field,
                    label + " must not exceed " + maximum + " characters."
            ));
        }
    }

    private static void checkNumber(
            List<ValidationError> errors,
            BigDecimal value,
            String field,
            String label
    ) {

        if (value != null &&
                (value.precision() > 18
                        || value.scale() > 4
                        || value.scale() < -12
                        || value.abs().compareTo(
                        MAX_NUMERIC_VALUE) > 0)) {

            errors.add(new ValidationError(
                    ERROR_CODE,
                    field,
                    label + " exceeds the permitted numeric format."
            ));
        }
    }
}