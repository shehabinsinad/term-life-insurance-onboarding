package com.insurance.onboarding.application.view;

import com.insurance.onboarding.application.history
        .DecisionHistoryView;
import com.insurance.onboarding.domain.proposal.Proposal;
import com.insurance.onboarding.domain.proposal.ProposalDetails;
import com.insurance.onboarding.domain.proposal.ProposalStatus;
import com.insurance.onboarding.domain.proposal.validation
        .ValidationError;

import java.time.Instant;
import java.util.List;

public record ProposalView(
        ProposalStatus status,
        ProposalDetails details,
        Instant createdAt,
        Instant updatedAt,
        List<ValidationError> validationErrors,
        List<DecisionHistoryView> history,
        ApplicantUnderwritingView underwriting,
        ApplicantPolicyView policy
) {

    public ProposalView {

        validationErrors = List.copyOf(validationErrors);
        history = List.copyOf(history);

        if (status == ProposalStatus.POLICY_ISSUED && policy == null) {
            throw new IllegalArgumentException(
                    "Issued proposal requires a policy summary"
            );
        }

        if (status != ProposalStatus.POLICY_ISSUED && policy != null) {
            throw new IllegalArgumentException(
                    "Policy summary is only available after issuance"
            );
        }

        if (policy != null && underwriting != null) {
            throw new IllegalArgumentException(
                    "Issued policy and actionable underwriting "
                            + "summary cannot coexist"
            );
        }
    }

    public static ProposalView from(
            Proposal proposal,
            List<ValidationError> validationErrors,
            List<DecisionHistoryView> history,
            ApplicantUnderwritingView underwriting,
            ApplicantPolicyView policy
    ) {
        return new ProposalView(

                proposal.getStatus(),
                proposal.getDetails(),
                proposal.getCreatedAt(),
                proposal.getUpdatedAt(),

                validationErrors,
                history,
                underwriting,
                policy
        );
    }

    @Override
    public String toString() {
        return "ProposalView[status="
                + status
                + ", validationErrorCount="
                + validationErrors.size()
                + ", historyCount="
                + history.size()
                + "]";
    }
}