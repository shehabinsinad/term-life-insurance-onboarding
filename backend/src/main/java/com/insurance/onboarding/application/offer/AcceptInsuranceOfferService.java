package com.insurance.onboarding.application.offer;

import com.insurance.onboarding.application.error.ApplicationErrorReason;
import com.insurance.onboarding.application.error.ApplicationRequestException;

import com.insurance.onboarding.application.history.DecisionHistoryService;
import com.insurance.onboarding.application.proposal.ProposalAccessService;
import com.insurance.onboarding.application.view.ProposalView;
import com.insurance.onboarding.application.view.ProposalViewAssembler;
import com.insurance.onboarding.application.shared.OperationTime;
import com.insurance.onboarding.domain.history.DecisionEventType;
import com.insurance.onboarding.domain.offer.*;
import com.insurance.onboarding.domain.policy.*;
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
public class AcceptInsuranceOfferService {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    AcceptInsuranceOfferService.class
            );

    private final ProposalAccessService accessService;
    private final ProposalRepository proposalRepository;
    private final InsuranceOfferRepository offerRepository;
    private final PolicyRepository policyRepository;
    private final PolicyNumberGenerator policyNumberGenerator;
    private final DecisionHistoryService historyService;
    private final ProposalViewAssembler proposalViewAssembler;

    public AcceptInsuranceOfferService(
            ProposalAccessService accessService,
            ProposalRepository proposalRepository,
            InsuranceOfferRepository offerRepository,
            PolicyRepository policyRepository,
            PolicyNumberGenerator policyNumberGenerator,
            DecisionHistoryService historyService,
            ProposalViewAssembler proposalViewAssembler
    ) {
        this.accessService = Objects.requireNonNull(accessService);
        this.proposalRepository = Objects.requireNonNull(proposalRepository);
        this.offerRepository = Objects.requireNonNull(offerRepository);
        this.policyRepository = Objects.requireNonNull(policyRepository);
        this.policyNumberGenerator = Objects.requireNonNull(policyNumberGenerator);
        this.historyService = Objects.requireNonNull(historyService);
        this.proposalViewAssembler = Objects.requireNonNull(proposalViewAssembler);
    }

    /**
    /** Accepts the offer, issues its policy and assembles the response in one transaction. */
    @Transactional
    public ProposalView accept(UUID userId, String reference, AcceptInsuranceOfferCommand command) {
        Proposal proposal = accessService.findAuthorizedProposalForUpdate(userId, reference);
        validateConfirmation(command);
        logger.debug("Explicit acceptance of the offer terms confirmed.");

        ProposalStatus previousStatus = proposal.getStatus();
        if (previousStatus == ProposalStatus.POLICY_ISSUED) {
            Policy existingPolicy = findExistingIssuedPolicy(proposal);
            logger.info("A policy was already issued. Returning the existing policy.");
            return readIssuedProposalView(existingPolicy);
        }
        if (!InsuranceOfferResponsePolicy.canRespondTo(previousStatus)) {
            throw new InvalidInsuranceOfferOperationException(
                    "This application is not eligible for offer acceptance."
            );
        }

        InsuranceOffer offer = findAssociatedOffer(proposal);
        InsuranceOfferResponsePolicy.validateOpenOffer(proposal, offer);
        if (policyRepository.findByProposalId(proposal.getId()).isPresent()) {
            throw new IllegalStateException("Open offer already has an issued policy");
        }

        Instant proposalTime = OperationTime.nowAtLeast(proposal.getUpdatedAt());
        Instant issuedAt = OperationTime.atLeast(proposalTime, offer.updatedAt());
        offer.accept(issuedAt);
        proposal.recordOfferAccepted(issuedAt);

        int policyTerm = offer.terms().pricingInput().policyTerm();
        PolicyPeriod period = PolicyPeriod.fromIssuance(issuedAt, policyTerm);
        PolicyNumber policyNumber = policyNumberGenerator.next(period.commencementDate());
        Policy policy = Policy.issue(PolicyId.generate(), policyNumber, proposal, offer, issuedAt);

        InsuranceOffer savedOffer = offerRepository.save(offer);
        Policy savedPolicy = policyRepository.save(policy);
        proposal.recordPolicyIssued(issuedAt);
        proposalRepository.save(proposal);

        recordAcceptance(proposal, savedOffer, previousStatus, issuedAt);
        recordIssuance(savedPolicy, issuedAt);
        logger.debug("Policy issuance prepared for commit (proposal {}).", proposal.getId().value());
        return readIssuedProposalView(savedPolicy);
    }

    private ProposalView readIssuedProposalView(Policy policy) {
        // Project the persisted representation through the repository mapper.
        Proposal proposal = proposalRepository.findById(policy.proposalId())
                .orElseThrow(() -> new IllegalStateException(
                        "Issued policy is missing its proposal"));

        if (proposal.getStatus() != ProposalStatus.POLICY_ISSUED) {
            throw new IllegalStateException(
                    "Issued policy has inconsistent proposal status"
            );
        }
        return proposalViewAssembler.assemble(proposal);
    }

    private void validateConfirmation(AcceptInsuranceOfferCommand command) {
        if (command == null || !command.hasAcceptedTerms()) {
            throw new ApplicationRequestException(ApplicationErrorReason.OFFER_ACCEPTANCE_REQUIRED);
        }
    }

    private InsuranceOffer findAssociatedOffer(Proposal proposal) {
        return offerRepository.findByProposalId(proposal.getId()).orElseThrow(
                () -> new IllegalStateException(
                        "Proposal is missing its associated insurance offer"
                )
        );
    }

    /**
     * Returns an existing issued policy without
     * repeating acceptance or issuance operations.
     */
    private Policy findExistingIssuedPolicy(Proposal proposal) {
        InsuranceOffer offer = findAssociatedOffer(proposal);
        if (!proposal.getId().equals(offer.proposalId()) || offer.status()
                != InsuranceOfferStatus.ACCEPTED) {

            throw new IllegalStateException(
                    "Issued proposal has inconsistent offer state"
            );
        }

        Policy policy = policyRepository.findByProposalId(proposal.getId()
            ).orElseThrow(
                        () -> new IllegalStateException(
                                "Issued proposal is missing its policy"
                        )
                );

        if (!proposal.getId().equals(
                policy.proposalId()
        ) || !offer.id().equals(
                policy.offerId()
        )) {

            throw new IllegalStateException(
                    "Issued policy has inconsistent aggregate relationships"
            );
        }

        return policy;
    }

    private void recordAcceptance(
            Proposal proposal,
            InsuranceOffer offer,
            ProposalStatus previousStatus,
            Instant occurredAt
    ) {

        historyService.record(

                proposal.getId(),
                DecisionEventType.INSURANCE_OFFER_ACCEPTED,

                Map.of(

                        "offerId",
                        offer.id().value().toString(),

                        "previousProposalStatus",
                        previousStatus.name(),

                        "proposalStatus",
                        ProposalStatus.OFFER_ACCEPTED.name(),

                        "previousOfferStatus",
                        InsuranceOfferStatus.OPEN.name(),

                        "offerStatus",
                        offer.status().name(),

                        "termsAccepted",
                        true
                ),

                occurredAt
        );
    }

    private void recordIssuance(
            Policy policy,
            Instant occurredAt
    ) {

        historyService.record(

                policy.proposalId(),
                DecisionEventType.POLICY_ISSUED,

                Map.of(

                        "policyId",
                        policy.id().value().toString(),

                        "policyNumber",
                        policy.policyNumber().value(),

                        "offerId",
                        policy.offerId().value().toString(),

                        "previousStatus",
                        ProposalStatus.OFFER_ACCEPTED.name(),

                        "status",
                        ProposalStatus.POLICY_ISSUED.name(),

                        "commencementDate",
                        policy.period()
                                .commencementDate()
                                .toString(),

                        "maturityDate",
                        policy.period()
                                .maturityDate()
                                .toString()
                ),

                occurredAt
        );
    }
}
