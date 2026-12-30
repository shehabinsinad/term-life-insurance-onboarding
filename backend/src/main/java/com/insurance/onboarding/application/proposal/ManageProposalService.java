package com.insurance.onboarding.application.proposal;

import com.insurance.onboarding.application.view.ProposalView;
import com.insurance.onboarding.application.view.ProposalViewAssembler;

import com.insurance.onboarding.application.history
        .DecisionHistoryService;
import com.insurance.onboarding.application.shared.OperationTime;
import com.insurance.onboarding.domain.history.DecisionEventType;
import com.insurance.onboarding.domain.offer.InsuranceOffer;
import com.insurance.onboarding.domain.offer.InsuranceOfferRepository;
import com.insurance.onboarding.domain.proposal.*;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class ManageProposalService {

    private static final Logger logger =
            LoggerFactory.getLogger(ManageProposalService.class);

    private final ProposalAccessService accessService;
    private final ProposalRepository proposalRepository;
    private final DecisionHistoryService historyService;
    private final InsuranceOfferRepository offerRepository;
    private final ProposalViewAssembler proposalViewAssembler;

    public ManageProposalService(
            ProposalAccessService accessService,
            ProposalRepository proposalRepository,
            DecisionHistoryService historyService,
            InsuranceOfferRepository offerRepository,
            ProposalViewAssembler proposalViewAssembler
    ) {
        this.accessService = accessService;
        this.proposalRepository = proposalRepository;
        this.historyService = historyService;
        this.offerRepository = offerRepository;
        this.proposalViewAssembler = Objects.requireNonNull(proposalViewAssembler);
    }

    @Transactional(readOnly = true)
    public List<ProposalSummary> list(UUID userId) {
        Instant now = OperationTime.now();
        return proposalRepository.findSummaries(userId).stream()
                .map(summary -> Proposal.isDraftExpired(summary.status(), summary.updatedAt(), now)
                        ? new ProposalSummary(summary.applicationReference(), ProposalStatus.EXPIRED,
                                summary.createdAt(), summary.updatedAt(), summary.sumAssured())
                        : summary)
                .sorted(Comparator.comparing(summary -> summary.status().isTerminal()))
                .toList();
    }

    /**
     * Retrieves a consistent applicant-facing view
     * of the authorized proposal.
     *
     * Lazy draft expiration and associated underwriting
     * reads occur while the proposal lock is held.
     */
    @Transactional
    public ProposalView resume(UUID userId, String reference) {

        Proposal proposal =
                accessService.findAuthorizedProposalForUpdate(
                        userId, reference
                );

        Instant now = OperationTime.nowAtLeast(proposal.getUpdatedAt());

        if (proposal.isDraftExpired(now)) {

            proposal.expireDraft(now);
            proposalRepository.save(proposal);
            historyService.recordDraftExpiration(proposal.getId(), now);

            logger.debug(
                    "Inactive draft marked expired, awaiting commit (proposal {}).",

                    proposal.getId().value()
            );
        }
        return proposalViewAssembler.assemble(proposal);
    }

    @Transactional
    public ProposalView updateDraft(
            UUID userId, String reference,
            CreateDraftCommand command
    ) {

        // Retrieve and lock the authorized proposal.
        Proposal proposal =
                accessService.findAuthorizedProposalForUpdate(
                        userId, reference
                );

        if (proposal.getStatus() != ProposalStatus.DRAFT) {
            throw new InvalidProposalOperationException(
                    "Only a draft application can be updated."
            );
        }

        Instant now = OperationTime.nowAtLeast(proposal.getUpdatedAt());
        ProposalDetails updatedDetails = command.toProposalDetails();
        ProposalInputValidator.validate(updatedDetails);

        proposal.updateDraft(updatedDetails, now);
        proposalRepository.save(proposal);

        logger.debug(
                "Draft checks passed. Changes prepared for commit (proposal {}).",
                proposal.getId().value()
        );

        return proposalViewAssembler.assemble(proposal);
    }

    @Transactional
    public ProposalView reopenForCorrection(
            UUID userId, String reference
    ) {


        Proposal proposal =
                accessService.findAuthorizedProposalForUpdate(
                        userId, reference);

        if (proposal.getStatus() != ProposalStatus.INVALID) {
            throw new InvalidProposalOperationException(
                    "Only an invalid application can be reopened."
            );
        }

        Instant now = OperationTime.nowAtLeast(proposal.getUpdatedAt()
        );

        proposal.reopenForCorrection(now);
        proposalRepository.save(proposal);

        historyService.record(

                proposal.getId(),
                DecisionEventType.REOPENED_FOR_CORRECTION,

                Map.of(

                        "previousStatus",
                        ProposalStatus.INVALID.name(),

                        "status",
                        ProposalStatus.DRAFT.name()
                ),

                now
        );

        logger.debug(
                "Correction draft prepared for commit (proposal {}).",

                proposal.getId().value()
        );

        return proposalViewAssembler.assemble(proposal);
    }

    @Transactional
    public ProposalView withdraw(UUID userId, String reference, WithdrawProposalCommand command) {

        /*
         * Authorization and workflow locking must happen
         * before inspecting or changing proposal status.
         */
        Proposal proposal =
                accessService.findAuthorizedProposalForUpdate(
                        userId, reference
                );

        ProposalStatus previousStatus = proposal.getStatus();

        Instant now = OperationTime.nowAtLeast(proposal.getUpdatedAt());

        var reason = command.validatedReason();
        proposal.withdraw(now);

        if (reason == WithdrawProposalCommand.Reason.PREMIUM_TOO_EXPENSIVE
                && previousStatus != ProposalStatus.ACCEPTED
                && previousStatus != ProposalStatus.ACCEPTED_WITH_TERMS) {
            throw new IllegalArgumentException("The premium reason requires an open offer.");
        }

        /*
         * Close any associated open insurance offer
         * before committing the proposal withdrawal.
         */
        withdrawAssociatedOffer(
                proposal,
                previousStatus,
                now
        );

        proposalRepository.save(proposal);

        Map<String, String> details = new HashMap<>();
        details.put("previousStatus", previousStatus.name());
        details.put("status", ProposalStatus.WITHDRAWN.name());
        details.put("reasonCode", reason.name());
        if (reason == WithdrawProposalCommand.Reason.OTHER) {
            details.put("otherReason", command.normalizedOtherReason());
        }
        historyService.record(proposal.getId(), DecisionEventType.WITHDRAWN, details, now);

        logger.debug(
                "Withdrawal checks passed. Application closure prepared for commit."
        );

        return proposalViewAssembler.assemble(proposal);
    }

    private void withdrawAssociatedOffer(
            Proposal proposal,
            ProposalStatus previousStatus,
            Instant now
    ) {

        boolean offerExpected = previousStatus
                == ProposalStatus.ACCEPTED || previousStatus
                == ProposalStatus.ACCEPTED_WITH_TERMS;

        var existingOffer =
                offerRepository.findByProposalId(
                        proposal.getId()
                );

        if (!offerExpected) {

            if (existingOffer.isPresent()) {
                throw new IllegalStateException(
                        "Unexpected insurance offer for proposal status"
                );
            }
            return;
        }

        InsuranceOffer offer =
                existingOffer.orElseThrow(
                        () -> new IllegalStateException(
                                "Accepted proposal is missing its insurance offer")
                );

        if (!offer.isOpen()) {

            throw new IllegalStateException(
                    "Accepted proposal does not have an open offer"
            );
        }

        /*
         * The InsuranceOffer aggregate protects its own
         * lifecycle and preserves its commercial terms.
         */
        offer.withdraw(now);

        InsuranceOffer savedOffer =
                offerRepository.save(offer);
        logger.debug("Associated offer closure prepared for commit (proposal {}).", proposal.getId().value());

        historyService.record(

                proposal.getId(),
                DecisionEventType.INSURANCE_OFFER_WITHDRAWN,

                Map.of(

                        "offerId",
                        savedOffer.id().value().toString(),

                        "previousStatus",
                        "OPEN",

                        "status",
                        savedOffer.status().name(),

                        "reason",
                        "PROPOSAL_WITHDRAWAL"
                ),

                now
        );
    }
}
