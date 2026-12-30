package com.insurance.onboarding.domain.proposal.risk;

/**
 * Serious declarations that can trigger mandatory
 * referral to a specialist underwriter.
 */
public enum SeriousCondition {

    TERMINAL_ILLNESS,
    RECENT_CANCER,
    RECENT_HEART_ATTACK,
    RECENT_STROKE,
    END_STAGE_ORGAN_FAILURE
}