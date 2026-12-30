package com.insurance.onboarding.application.view;

/**
 * Applicant-facing underwriting outcomes.
 *
 * Technical execution states and internal failure
 * classifications are not exposed directly.
 */
public enum ApplicantUnderwritingOutcome {
    AWAITING_ASSESSMENT,
    ASSESSMENT_IN_PROGRESS,
    ACCEPTED,
    ACCEPTED_WITH_TERMS,
    REFERRED_TO_UNDERWRITER,
    PENDING
}