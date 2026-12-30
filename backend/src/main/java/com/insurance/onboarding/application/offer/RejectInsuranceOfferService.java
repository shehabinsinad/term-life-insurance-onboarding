package com.insurance.onboarding.application.offer;

import com.insurance.onboarding.application.history.DecisionHistoryService;

import com.insurance.onboarding.application.view.ProposalViewAssembler;

import com.insurance.onboarding.application.proposal.ProposalAccessService;
import com.insurance.onboarding.application.view.ProposalView;

import com.insurance.onboarding.application.shared.OperationTime;

import com.insurance.onboarding.domain.history.DecisionEventType;

import com.insurance.onboarding.domain.offer.*;
import com.insurance.onboarding.domain.proposal.Proposal;
import com.insurance.onboarding.domain.proposal.ProposalRepository;
import com.insurance.onboarding.domain.proposal.ProposalStatus;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

@Service
public class RejectInsuranceOfferService {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    RejectInsuranceOfferService.class
            );

    private final ProposalAccessService accessService;
    private final ProposalRepository proposalRepository;
    private final InsuranceOfferRepository offerRepository;
    private final DecisionHistoryService historyService;
    private final ProposalViewAssembler proposalViewAssembler;

    public RejectInsuranceOfferService(
            ProposalAccessService accessService,
            ProposalRepository proposalRepository,
            InsuranceOfferRepository offerRepository,
            DecisionHistoryService historyService,
            ProposalViewAssembler proposalViewAssembler
    ) {

        this.accessService = Objects.requireNonNull(accessService);
        this.proposalRepository = Objects.requireNonNull(proposalRepository);
        this.offerRepository = Objects.requireNonNull(offerRepository);
        this.historyService = Objects.requireNonNull(historyService);
        this.proposalViewAssembler = Objects.requireNonNull(proposalViewAssembler);
    }

    /**
     * Atomically rejects the applicant's insurance
     * offer and closes the proposal.
     *
     * Repeating a successfully completed rejection
     * returns the existing state without recording
     * duplicate business events.
     */
    @Transactional
    public ProposalView reject(UUID userId, String reference) {

        Proposal proposal =
                accessService.findAuthorizedProposalForUpdate(
                        userId, reference
                );

        ProposalStatus previousStatus = proposal.getStatus();

        /*
         * Idempotent response to a previously
         * completed rejection.
         */
        if (previousStatus == ProposalStatus.OFFER_REJECTED) {
            return existingRejectedView(proposal);
        }

        if (!InsuranceOfferResponsePolicy.canRespondTo(previousStatus)) {

            throw new InvalidInsuranceOfferOperationException(
                    "This application is not eligible "
                            + "for offer rejection."
            );
        }

        InsuranceOffer offer = findAssociatedOffer(proposal);
        InsuranceOfferResponsePolicy.validateOpenOffer(proposal, offer);

        /*
         * Select an operation timestamp that cannot
         * precede either aggregate's last update.
         */
        Instant now =
                OperationTime.nowAtLeast(
                        proposal.getUpdatedAt()
                );

        now = OperationTime.atLeast(now, offer.updatedAt());

        /*
         * Both aggregates protect their own
         * lifecycle transitions.
         */
        offer.reject(now);
        proposal.recordOfferRejected(now);

        InsuranceOffer savedOffer = offerRepository.save(offer);

        proposalRepository.save(proposal);

        historyService.record(

                proposal.getId(),
                DecisionEventType.INSURANCE_OFFER_REJECTED,

                Map.of(

                        "offerId",
                        savedOffer.id().value().toString(),

                        "previousProposalStatus",
                        previousStatus.name(),

                        "proposalStatus",
                        ProposalStatus.OFFER_REJECTED.name(),

                        "previousOfferStatus",
                        InsuranceOfferStatus.OPEN.name(),

                        "offerStatus",
                        savedOffer.status().name()
                ),

                now
        );

        logger.debug(
                "Insurance offer rejection prepared for commit (proposal {}).", proposal.getId().value()
        );

        /*
         * Rejected applications do not expose an
         * actionable underwriting offer.
         */
        return proposalViewAssembler.assemble(proposal);
    }

    private ProposalView existingRejectedView(Proposal proposal) {

        InsuranceOffer offer = findAssociatedOffer(proposal);

        if (!proposal.getId().equals(offer.proposalId()) || offer.status()
                != InsuranceOfferStatus.REJECTED) {

            throw new IllegalStateException(
                    "Rejected proposal has inconsistent offer state"
            );
        }

        return proposalViewAssembler.assemble(proposal);
    }

    private InsuranceOffer findAssociatedOffer(Proposal proposal) {

        return offerRepository.findByProposalId(proposal.getId()).orElseThrow(
                () -> new IllegalStateException(
                        "Proposal is missing its associated insurance offer")
        );
    }
}
