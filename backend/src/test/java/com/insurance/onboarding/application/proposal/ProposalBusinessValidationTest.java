package com.insurance.onboarding.application.proposal;

import com.insurance.onboarding.domain.proposal.*;
import com.insurance.onboarding.domain.proposal.validation.ProposalValidator;
import com.insurance.onboarding.domain.proposal.validation.RawProposalInput;
import com.insurance.onboarding.domain.proposal.validation.RawProposalInput.RawApplicantDetails;
import com.insurance.onboarding.domain.proposal.validation.ValidationError;
import com.insurance.onboarding.integration.support.ProposalTestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class ProposalBusinessValidationTest {
    private static final LocalDate ASSESSMENT_DATE = LocalDate.of(2026, 11, 27);
    private final ProposalValidator validator = new ProposalValidator();

    @ParameterizedTest(name = "V1 {0}")
    @CsvSource({
            "email, Synthetic Applicant, malformed-email, 9876543210",
            "phoneNumber, Synthetic Applicant, applicant@example.com, 0123456789"
    })
    void requiresIdentificationAndWellFormedContact(String field, String name, String email, String phone) {
        var proposal = withApplicant(a -> new RawApplicantDetails(name, email, phone,
                a.dateOfBirth(), a.gender(), a.address(), a.occupation(), a.occupationCategory(), a.annualIncome()));
        assertError(proposal, "V1", field);
    }

    @Test
    void acceptsAge65AndRejects66() {
        assertValid(financialProposal(65, "600000", "1000000", 5, "0"));
        assertError(financialProposal(66, "600000", "1000000", 5, "0"), "V2", "dateOfBirth");
    }

    @Test
    void acceptsTheMinimumSumAssuredAndRejectsOnePaisaBelowIt() {
        assertValid(financialProposal(30, "600000", "50000", 20, "0"));
        assertError(financialProposal(30, "600000", "49999.99", 20, "0"), "V3", "sumAssured");
    }

    @Test
    void acceptsMaturityAge75AndRejects76() {
        assertValid(financialProposal(60, "600000", "1000000", 15, "0"));
        assertError(financialProposal(60, "600000", "1000000", 16, "0"), "V4", "policyTerm");
    }

    @ParameterizedTest(name = "V5 {4} boundary")
    @CsvSource({
            "100,30,99.99,30,heightCm",
            "140,25,140,24.99,weightKg",
            "200,48,200,47.99,bodyMassIndex"
    })
    void verifiesHeightWeightAndUnroundedBmi(
            String validHeight, String validWeight, String invalidHeight, String invalidWeight, String field) {
        assertValid(withMeasurements(validHeight, validWeight));
        assertError(withMeasurements(invalidHeight, invalidWeight), "V5", field);
    }

    @ParameterizedTest(name = "V6 income {0}, existing cover {1}")
    @CsvSource({
            "60000,200000,VALID",
            "60000,200000.01,sumAssured"
    })
    void includesExistingCoverInTheIncomeLimit(String income, String existing, String field) {
        var proposal = financialProposal(30, income, "1000000", 20, existing);
        if (field.equals("VALID")) {
            assertValid(proposal);
        } else {
            assertError(proposal, "V6", field);
        }
    }

    @Test
    void reportsBothMissingIntakeDeclarationsTogether() {
        var input = baseline();
        var proposal = new RawProposalInput(input.applicantDetails(), input.coverageRequirements(),
                input.healthDeclaration(), input.lifestyleDeclaration(), new ConsentDeclaration(false, null),
                input.seriousMedicalDeclaration());

        assertThat(errors(proposal)).extracting(ValidationError::ruleCode, ValidationError::field)
                .containsExactlyInAnyOrder(tuple("V8", "informationIsTrue"),
                        tuple("V8", "automatedAssessmentConsent"));
    }

    @Test
    void returnsTheExactAggregatedBusinessErrors() {
        assertThat(errors(financialProposal(70, "50000", "3000000", 20, "0")))
                .extracting(ValidationError::ruleCode, ValidationError::field)
                .containsExactlyInAnyOrder(tuple("V2", "dateOfBirth"), tuple("V3", "sumAssured"),
                        tuple("V4", "policyTerm"), tuple("V6", "sumAssured"));
    }

    @Test
    void rejectsMedicationDetailsWithANegativeDeclaration() {
        var input = baseline();
        var health = new HealthDeclaration(new BigDecimal("170"), new BigDecimal("70"), false, false,
                false, Set.of(), null, false, Set.of(), null, false, "Synthetic medication");
        var proposal = new RawProposalInput(input.applicantDetails(), input.coverageRequirements(), health,
                input.lifestyleDeclaration(), input.consentDeclaration(), input.seriousMedicalDeclaration());

        assertError(proposal, "V9", "medicationDetails");
    }

    @Test
    void returnsGroupedStorageErrorsForAnOtherwiseEligibleProposal() {
        var proposal = withApplicant(a -> new RawApplicantDetails(a.fullName(), a.email(), a.phoneNumber(),
                a.dateOfBirth(), a.gender(), "X".repeat(1001), "X".repeat(151),
                a.occupationCategory(), a.annualIncome()));
        assertValid(proposal);
        assertThat(ProposalInputValidator.collectErrors(proposal))
                .extracting(ValidationError::ruleCode, ValidationError::field)
                .containsExactly(tuple("INPUT_FORMAT", "address"), tuple("INPUT_FORMAT", "occupation"));
    }

    private List<ValidationError> errors(RawProposalInput proposal) {
        return validator.validate(proposal, ASSESSMENT_DATE).errors();
    }

    private void assertValid(RawProposalInput proposal) {
        assertThat(errors(proposal)).isEmpty();
    }

    private void assertError(RawProposalInput proposal, String rule, String field) {
        assertThat(errors(proposal)).extracting(ValidationError::ruleCode, ValidationError::field)
                .contains(tuple(rule, field));
    }

    private static RawProposalInput baseline() {
        var input = ProposalTestData.validProposal().toRawProposalInput();
        var a = input.applicantDetails();
        var applicant = new RawApplicantDetails(a.fullName(), a.email(), a.phoneNumber(),
                ASSESSMENT_DATE.minusYears(30), a.gender(), a.address(), a.occupation(),
                a.occupationCategory(), a.annualIncome());
        return new RawProposalInput(applicant, input.coverageRequirements(), input.healthDeclaration(),
                input.lifestyleDeclaration(), input.consentDeclaration(), input.seriousMedicalDeclaration());
    }

    private static RawProposalInput withApplicant(UnaryOperator<RawApplicantDetails> variation) {
        var input = baseline();
        return new RawProposalInput(variation.apply(input.applicantDetails()), input.coverageRequirements(),
                input.healthDeclaration(), input.lifestyleDeclaration(), input.consentDeclaration(),
                input.seriousMedicalDeclaration());
    }

    private static RawProposalInput financialProposal(int age, String income, String cover, int term, String existing) {
        var input = baseline();
        var a = input.applicantDetails();
        var applicant = new RawApplicantDetails(a.fullName(), a.email(), a.phoneNumber(), ASSESSMENT_DATE.minusYears(age),
                a.gender(), a.address(), a.occupation(), a.occupationCategory(), new BigDecimal(income));
        return new RawProposalInput(applicant, new CoverageRequirements(new BigDecimal(cover), term, "ANNUALLY"),
                input.healthDeclaration(), new LifestyleDeclaration(false, null, false, null, new BigDecimal(existing)),
                input.consentDeclaration(), input.seriousMedicalDeclaration());
    }

    private static RawProposalInput withMeasurements(String height, String weight) {
        var input = baseline();
        var health = new HealthDeclaration(new BigDecimal(height), new BigDecimal(weight), false, false,
                false, Set.of(), null, false, Set.of(), null, false, null);
        return new RawProposalInput(input.applicantDetails(), input.coverageRequirements(), health,
                input.lifestyleDeclaration(), input.consentDeclaration(), input.seriousMedicalDeclaration());
    }
}
