package com.insurance.onboarding.infrastructure.persistence.proposal;

import com.insurance.onboarding.domain.proposal.ConsentDeclaration;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class ConsentEmbeddable {

    @Column(name = "information_is_true")
    private Boolean informationIsTrue;

    @Column(name = "automated_assessment_consent")
    private Boolean automatedAssessmentConsent;

    protected ConsentEmbeddable() {}

    public ConsentEmbeddable(ConsentDeclaration consent) {
        this.informationIsTrue = consent.informationIsTrue();
        this.automatedAssessmentConsent = consent.automatedAssessmentConsent();
    }

    public ConsentDeclaration toDomain() {
        return new ConsentDeclaration(
                informationIsTrue,
                automatedAssessmentConsent
        );
    }
}