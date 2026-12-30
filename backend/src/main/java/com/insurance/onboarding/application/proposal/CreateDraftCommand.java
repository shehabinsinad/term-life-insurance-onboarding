package com.insurance.onboarding.application.proposal;

import com.insurance.onboarding.domain.proposal.*;

import com.insurance.onboarding.domain.proposal.risk
        .OccupationCategory;

import com.insurance.onboarding.domain.proposal.risk
        .SeriousMedicalDeclaration;

import com.insurance.onboarding.domain.proposal.validation
        .RawProposalInput;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateDraftCommand(
        String fullName,
        String email,
        String phoneNumber,
        LocalDate dateOfBirth,
        String gender,
        String address,
        String occupation,
        OccupationCategory occupationCategory,
        BigDecimal annualIncome,
        CoverageRequirements coverageRequirements,
        HealthDeclaration healthDeclaration,
        LifestyleDeclaration lifestyleDeclaration,
        ConsentDeclaration consentDeclaration,
        SeriousMedicalDeclaration seriousMedicalDeclaration
) {

    public ProposalDetails toProposalDetails() {

        ApplicantDetails applicant = new ApplicantDetails(
                        fullName,
                        new ContactDetails(email, phoneNumber),
                        dateOfBirth,
                        gender,
                        address,
                        occupation,
                        occupationCategory,
                        annualIncome
                );

        return new ProposalDetails(
                applicant,
                coverageRequirements,
                healthDeclaration,
                lifestyleDeclaration,
                consentDeclaration,
                seriousMedicalDeclaration
        );
    }

    public RawProposalInput toRawProposalInput() {

        return new RawProposalInput(
                new RawProposalInput.RawApplicantDetails(
                        fullName,
                        email,
                        phoneNumber,
                        dateOfBirth,
                        gender,
                        address,
                        occupation,
                        occupationCategory,
                        annualIncome
                ),

                coverageRequirements,
                healthDeclaration,
                lifestyleDeclaration,
                consentDeclaration,
                seriousMedicalDeclaration
        );
    }

    @Override
    public String toString() {
        return "CreateDraftCommand[redacted]";
    }
}