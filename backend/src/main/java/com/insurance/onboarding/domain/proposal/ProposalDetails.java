package com.insurance.onboarding.domain.proposal;

import com.insurance.onboarding.domain.proposal.risk
        .SeriousMedicalDeclaration;

import java.util.Objects;

public record ProposalDetails(

        ApplicantDetails applicantDetails,
        CoverageRequirements coverageRequirements,
        HealthDeclaration healthDeclaration,
        LifestyleDeclaration lifestyleDeclaration,
        ConsentDeclaration consentDeclaration,
        SeriousMedicalDeclaration seriousMedicalDeclaration

) {

    public ProposalDetails {

        Objects.requireNonNull(
                applicantDetails,
                "Applicant details are required");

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

    public ProposalDetails(ApplicantDetails applicantDetails) {
        this(
                applicantDetails,
                null,
                null,
                null,
                null,
                null
        );
    }
}