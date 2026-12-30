package com.insurance.onboarding.domain.proposal;

public record ConsentDeclaration(
        Boolean informationIsTrue,
        Boolean automatedAssessmentConsent
) { }