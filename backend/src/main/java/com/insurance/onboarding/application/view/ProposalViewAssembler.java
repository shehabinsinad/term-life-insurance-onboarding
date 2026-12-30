package com.insurance.onboarding.application.view;

import com.insurance.onboarding.application.history.DecisionHistoryService;



import com.insurance.onboarding.domain.proposal.Proposal;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Centralizes applicant-facing proposal response assembly.
 *
 * Callers must authorize the proposal before requesting
 * its applicant-facing representation.
 */
@Component
public class ProposalViewAssembler {

    private final DecisionHistoryService historyService;
    private final ApplicantUnderwritingQueryService underwritingQueryService;
    private final ApplicantPolicyQueryService policyQueryService;

    public ProposalViewAssembler(
            DecisionHistoryService historyService,
            ApplicantUnderwritingQueryService underwritingQueryService,
            ApplicantPolicyQueryService policyQueryService
    ) {
        this.historyService = Objects.requireNonNull(historyService);
        this.underwritingQueryService = Objects.requireNonNull(underwritingQueryService);
        this.policyQueryService = Objects.requireNonNull(policyQueryService);
    }

    /**
     * Builds a consistent applicant-facing response
     * from the authorized proposal and its projections.
     */
    @Transactional(
            propagation = Propagation.MANDATORY,
            readOnly = true
    )
    public ProposalView assemble(Proposal proposal) {

        Objects.requireNonNull(
                proposal,
                "Proposal is required"
        );

        ApplicantUnderwritingView underwriting = underwritingQueryService.findFor(proposal);
        ApplicantPolicyView policy = policyQueryService.findFor(proposal);

        var history = historyService.readApplicantHistory(proposal.getId(), proposal.getStatus());
        return ProposalView.from(
                proposal,
                history.validationErrors(),
                history.events(),
                underwriting,
                policy
        );
    }
}
