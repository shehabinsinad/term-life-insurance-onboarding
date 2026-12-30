package com.insurance.onboarding.domain.underwriting;

import com.insurance.onboarding.domain.proposal.risk.SeriousCondition;
import com.insurance.onboarding.domain.proposal.risk.SeriousMedicalDeclaration;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Evaluates serious medical declarations that require
 * mandatory referral before AI risk assessment.
 */
public final class MandatoryMedicalReferralPolicy {

    /**
     * Returns a completed rule-based assessment when
     * at least one mandatory referral condition applies.
     *
     * An empty result means the proposal can proceed
     * to AI risk estimation.
     */
    public Optional<UnderwritingAssessment> evaluate(
            SeriousMedicalDeclaration declaration,
            Instant assessedAt
    ) {

        Objects.requireNonNull(
                declaration,
                "Serious medical declaration is required"
        );

        Objects.requireNonNull(
                assessedAt,
                "Assessment timestamp is required"
        );

        if (!declaration.isComplete()) {

            throw new IllegalArgumentException(
                    "Serious medical declarations must be complete "
                            + "before underwriting."
            );
        }

        Set<SeriousCondition> declaredConditions = declaration.declaredConditions();

        if (declaredConditions.isEmpty()) {
            return Optional.empty();
        }

        EnumSet<MedicalReferralReason> reasons =
                EnumSet.noneOf(MedicalReferralReason.class);

        for (SeriousCondition condition : declaredConditions) {
            reasons.add(toReferralReason(condition));
        }

        UnderwritingAssessment assessment = UnderwritingAssessment.ruleReferral(
                reasons,
                UnderwritingRiskRules.POLICY_VERSION,
                assessedAt
        );

        return Optional.of(assessment);
    }

    /**
     * Translates applicant declarations into
     * underwriting decision evidence.
     */
    private MedicalReferralReason toReferralReason(SeriousCondition condition) {

        return switch (condition) {

            case TERMINAL_ILLNESS ->
                    MedicalReferralReason.TERMINAL_ILLNESS;

            case RECENT_CANCER ->
                    MedicalReferralReason.RECENT_CANCER;

            case RECENT_HEART_ATTACK ->
                    MedicalReferralReason.RECENT_HEART_ATTACK;

            case RECENT_STROKE ->
                    MedicalReferralReason.RECENT_STROKE;

            case END_STAGE_ORGAN_FAILURE ->
                    MedicalReferralReason.END_STAGE_ORGAN_FAILURE;
        };
    }
}