package com.insurance.onboarding.domain.proposal.validation;

/**
 * Identifies a violated business rule and the field
 * that the applicant needs to correct.
 */
public record ValidationError(
        String ruleCode,
        String field,
        String message
) {
}