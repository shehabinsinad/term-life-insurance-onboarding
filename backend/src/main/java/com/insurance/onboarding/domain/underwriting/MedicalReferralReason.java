package com.insurance.onboarding.domain.underwriting;

/**
 * Identifies a medical declaration requiring
 * mandatory referral before AI assessment.
 */
public enum MedicalReferralReason {
    TERMINAL_ILLNESS,
    RECENT_CANCER,
    RECENT_HEART_ATTACK,
    RECENT_STROKE,
    END_STAGE_ORGAN_FAILURE
}