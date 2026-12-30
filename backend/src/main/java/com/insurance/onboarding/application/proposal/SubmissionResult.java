package com.insurance.onboarding.application.proposal;

import com.insurance.onboarding.domain.proposal.ProposalStatus;
import com.insurance.onboarding.domain.proposal.validation.ValidationError;

import java.util.List;

/**
 * Represents the outcome of a formal submission attempt.
 *
 * persisted indicates whether the submission outcome
 * was successfully recorded against a proposal.
 */
public record SubmissionResult(
        String applicationReference,
        ProposalStatus status,
        boolean persisted,
        List<ValidationError> errors
) {

    public SubmissionResult {
        errors = List.copyOf(errors);
    }

    @Override
    public String toString() {
        return "SubmissionResult[status=" + status
                + ", persisted=" + persisted
                + ", errorCount=" + errors.size() + "]";
    }
}