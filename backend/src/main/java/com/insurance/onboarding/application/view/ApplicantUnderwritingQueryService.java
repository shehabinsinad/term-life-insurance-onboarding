package com.insurance.onboarding.application.view;

import com.insurance.onboarding.domain.offer.InsuranceOfferRepository;

import com.insurance.onboarding.domain.proposal.Proposal;
import com.insurance.onboarding.domain.proposal.ProposalStatus;

import com.insurance.onboarding.domain.underwriting.UnderwritingCaseRepository;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Retrieves persisted underwriting information for
 * an already authorized proposal.
 *
 * The caller must hold the proposal row lock within
 * the current transaction.
 */
public class ApplicantUnderwritingQueryService {

    private final UnderwritingCaseRepository caseRepository;
    private final InsuranceOfferRepository offerRepository;
    private final ApplicantUnderwritingProjectionService projectionService;

    public ApplicantUnderwritingQueryService(
            UnderwritingCaseRepository caseRepository,
            InsuranceOfferRepository offerRepository,
            ApplicantUnderwritingProjectionService projectionService
    ) {
        this.caseRepository = Objects.requireNonNull(caseRepository);
        this.offerRepository = Objects.requireNonNull(offerRepository);
        this.projectionService = Objects.requireNonNull(projectionService);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ApplicantUnderwritingView findFor(Proposal proposal) {

        Objects.requireNonNull(proposal);

        ProposalStatus status = proposal.getStatus();

        /*
         * Only accepted proposals require model
         * evidence and persisted financial terms.
         */
        if (status != ProposalStatus.ACCEPTED
                && status != ProposalStatus.ACCEPTED_WITH_TERMS) {

            return projectionService.project(
                    status,
                    null,
                    null
            );
        }

        var underwritingCase = caseRepository.findByProposalId(
                proposal.getId()).orElseThrow(
                        () -> new IllegalStateException(
                                "Accepted proposal is missing underwriting case"
                        )
                );

        if (!underwritingCase.isCompleted()) {
            throw new IllegalStateException(
                    "Accepted proposal has incomplete underwriting case"
            );
        }

        var offer = offerRepository.findByProposalId(
                proposal.getId()
                ).orElseThrow(
                        () -> new IllegalStateException(
                                "Accepted proposal is missing insurance offer"
                        )
                );

        return projectionService.project(
                status,
                underwritingCase.getAssessment(),
                offer
        );
    }
}