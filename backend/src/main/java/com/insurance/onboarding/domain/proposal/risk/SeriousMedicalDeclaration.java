package com.insurance.onboarding.domain.proposal.risk;

import java.util.EnumSet;
import java.util.Set;

/**
 * Explicit applicant declarations concerning serious
 * medical conditions.
 *
 * Boolean values deliberately support three states:
 * true  - Yes
 * false - No
 * null  - Not answered
 */
public record SeriousMedicalDeclaration(
        Boolean terminalIllness,
        Boolean recentCancer,
        Boolean recentHeartAttack,
        Boolean recentStroke,
        Boolean endStageOrganFailure
) {

    public static SeriousMedicalDeclaration empty() {
        return new SeriousMedicalDeclaration(
                null,
                null,
                null,
                null,
                null
        );
    }

    public boolean isComplete() {
        return terminalIllness != null
                && recentCancer != null
                && recentHeartAttack != null
                && recentStroke != null
                && endStageOrganFailure != null;
    }

    /**
     * Returns all serious conditions explicitly declared
     * by the applicant.
     *
     * This does not make an underwriting decision.
     */
    public Set<SeriousCondition> declaredConditions() {

        EnumSet<SeriousCondition> conditions =
                EnumSet.noneOf(SeriousCondition.class);

        if (Boolean.TRUE.equals(terminalIllness)) {
            conditions.add(SeriousCondition.TERMINAL_ILLNESS);
        }

        if (Boolean.TRUE.equals(recentCancer)) {
            conditions.add(SeriousCondition.RECENT_CANCER);
        }

        if (Boolean.TRUE.equals(recentHeartAttack)) {
            conditions.add(SeriousCondition.RECENT_HEART_ATTACK);
        }

        if (Boolean.TRUE.equals(recentStroke)) {
            conditions.add(SeriousCondition.RECENT_STROKE);
        }

        if (Boolean.TRUE.equals(endStageOrganFailure)) {
            conditions.add(SeriousCondition.END_STAGE_ORGAN_FAILURE);
        }

        return Set.copyOf(conditions);
    }
}