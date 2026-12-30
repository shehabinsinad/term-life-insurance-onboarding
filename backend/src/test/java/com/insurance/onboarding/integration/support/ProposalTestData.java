package com.insurance.onboarding.integration.support;

import com.insurance.onboarding.application.proposal
        .CreateDraftCommand;

import com.insurance.onboarding.domain.proposal.*;
import com.insurance.onboarding.domain.proposal.risk.MedicalConditionCategory;
import com.insurance.onboarding.domain.proposal.risk
        .OccupationCategory;

import com.insurance.onboarding.domain.proposal.risk
        .SeriousMedicalDeclaration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

public final class ProposalTestData {

    private ProposalTestData() {
    }

    public static CreateDraftCommand terminalIllnessProposal() {
        var applicant = validProposal();
        var medical = new HealthDeclaration(new BigDecimal("170"), new BigDecimal("70"), false, false,
                true, Set.of(MedicalConditionCategory.OTHER), "Synthetic terminal diagnosis",
                false, Set.of(), null, false, null);
        return new CreateDraftCommand(applicant.fullName(), applicant.email(), applicant.phoneNumber(),
                applicant.dateOfBirth(), applicant.gender(), applicant.address(), applicant.occupation(),
                applicant.occupationCategory(), applicant.annualIncome(), applicant.coverageRequirements(),
                medical, applicant.lifestyleDeclaration(), applicant.consentDeclaration(),
                new SeriousMedicalDeclaration(true, false, false, false, false));
    }

    /**
     * Creates a complete, eligible application
     * containing synthetic applicant information.
     */
    public static CreateDraftCommand validProposal() {

        String identifier = UUID.randomUUID().toString();

        LocalDate today = LocalDate.now(
                ZoneId.of("Asia/Kolkata")
        );

        return new CreateDraftCommand(

                "Integration Test Applicant",

                "test-" + identifier + "@example.com",

                "9876543210",

                today.minusYears(30),

                "MALE",

                "Synthetic test address",

                "Software Engineer",

                OccupationCategory.OFFICE,

                new BigDecimal("600000"),

                new CoverageRequirements(
                        new BigDecimal("1000000"),
                        20,
                        "ANNUALLY"
                ),

                new HealthDeclaration(
                        new BigDecimal("170"),
                        new BigDecimal("70"),
                        false,
                        false,
                        false,
                        Set.of(),
                        null,
                        false,
                        Set.of(),
                        null,
                        false,
                        null
                ),

                new LifestyleDeclaration(
                        false,
                        null,
                        false,
                        null,
                        BigDecimal.ZERO
                ),

                new ConsentDeclaration(
                        true,
                        true
                ),

                new SeriousMedicalDeclaration(
                        false,
                        false,
                        false,
                        false,
                        false
                )
        );
    }

    /**
     * Changes coverage and income while preserving
     * the applicant's identity and other information.
     */
    public static CreateDraftCommand withFinancialDetails(
            CreateDraftCommand original,
            String income,
            String sumAssured
    ) {

        return new CreateDraftCommand(

                original.fullName(),
                original.email(),
                original.phoneNumber(),
                original.dateOfBirth(),
                original.gender(),
                original.address(),
                original.occupation(),
                original.occupationCategory(),

                new BigDecimal(income),

                new CoverageRequirements(
                        new BigDecimal(sumAssured),
                        original.coverageRequirements()
                                .policyTerm(),
                        original.coverageRequirements()
                                .paymentFrequency()
                ),

                original.healthDeclaration(),
                original.lifestyleDeclaration(),
                original.consentDeclaration(),
                original.seriousMedicalDeclaration()
        );
    }
}
