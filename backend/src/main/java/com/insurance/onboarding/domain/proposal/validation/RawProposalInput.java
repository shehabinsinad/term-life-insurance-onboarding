package com.insurance.onboarding.domain.proposal.validation;

import com.insurance.onboarding.domain.proposal.*;

import com.insurance.onboarding.domain.proposal.risk
        .OccupationCategory;

import com.insurance.onboarding.domain.proposal.risk
        .SeriousMedicalDeclaration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record RawProposalInput(

        RawApplicantDetails applicantDetails,
        CoverageRequirements coverageRequirements,
        HealthDeclaration healthDeclaration,
        LifestyleDeclaration lifestyleDeclaration,
        ConsentDeclaration consentDeclaration,
        SeriousMedicalDeclaration seriousMedicalDeclaration

) {

    public record RawApplicantDetails(

            String fullName,
            String email,
            String phoneNumber,
            LocalDate dateOfBirth,
            String gender,
            String address,
            String occupation,
            OccupationCategory occupationCategory,
            BigDecimal annualIncome

    ) {
    }

    public RawProposalInput {

        Objects.requireNonNull(applicantDetails);

        if (coverageRequirements == null) {
            coverageRequirements = new CoverageRequirements(
                    null, null, null);
        }

        if (healthDeclaration == null) {
            healthDeclaration = HealthDeclaration.empty();
        }

        if (lifestyleDeclaration == null) {
            lifestyleDeclaration = new LifestyleDeclaration(
                    null, null, null, null, null);
        }

        if (consentDeclaration == null) {
            consentDeclaration = new ConsentDeclaration(
                    null, null);
        }

        if (seriousMedicalDeclaration == null) {
            seriousMedicalDeclaration = SeriousMedicalDeclaration.empty();
        }
    }

    public static RawProposalInput from(ProposalDetails details) {

        ApplicantDetails applicant = details.applicantDetails();

        return new RawProposalInput(
                new RawApplicantDetails(
                        applicant.fullName(),
                        applicant.contactDetails().email(),
                        applicant.contactDetails().phoneNumber(),
                        applicant.dateOfBirth(),
                        applicant.gender(),
                        applicant.address(),
                        applicant.occupation(),
                        applicant.occupationCategory(),
                        applicant.annualIncome()
                ),

                details.coverageRequirements(),
                details.healthDeclaration(),
                details.lifestyleDeclaration(),
                details.consentDeclaration(),
                details.seriousMedicalDeclaration()
        );
    }
}