package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.proposal.ProposalId;

import java.time.LocalDate;

/**
 * Retrieves the assessment date belonging to the
 * proposal's latest successful submission validation.
 */
public interface SubmissionAssessmentDateResolver {
    LocalDate resolve(ProposalId proposalId);
}