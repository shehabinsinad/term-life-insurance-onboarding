package com.insurance.onboarding.infrastructure.persistence.proposal;

import com.insurance.onboarding.domain.proposal.risk
        .SeriousMedicalDeclaration;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class SeriousMedicalEmbeddable {

    @Column(name = "terminal_illness")
    private Boolean terminalIllness;

    @Column(name = "recent_cancer")
    private Boolean recentCancer;

    @Column(name = "recent_heart_attack")
    private Boolean recentHeartAttack;

    @Column(name = "recent_stroke")
    private Boolean recentStroke;

    @Column(name = "end_stage_organ_failure")
    private Boolean endStageOrganFailure;

    protected SeriousMedicalEmbeddable() {
    }

    public SeriousMedicalEmbeddable(
            SeriousMedicalDeclaration declaration
    ) {

        this.terminalIllness = declaration.terminalIllness();
        this.recentCancer = declaration.recentCancer();
        this.recentHeartAttack = declaration.recentHeartAttack();
        this.recentStroke = declaration.recentStroke();
        this.endStageOrganFailure = declaration.endStageOrganFailure();
    }

    public SeriousMedicalDeclaration toDomain() {

        return new SeriousMedicalDeclaration(
                terminalIllness,
                recentCancer,
                recentHeartAttack,
                recentStroke,
                endStageOrganFailure
        );
    }
}