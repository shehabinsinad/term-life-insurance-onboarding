package com.insurance.onboarding.domain.underwriting;

/**
 * Represents a completed underwriting decision.
 * <p>
 * Technical failures and pending assessments
 * are not completed underwriting decisions.
 */
public enum UnderwritingDecision {
    ACCEPT,
    ACCEPT_WITH_TERMS,
    REFER_TO_UNDERWRITER
}