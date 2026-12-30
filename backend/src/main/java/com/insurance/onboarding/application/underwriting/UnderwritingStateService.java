package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.application.offer.InsuranceOfferFactory;
import com.insurance.onboarding.application.history.DecisionHistoryService;
import com.insurance.onboarding.application.shared.OperationTime;
import com.insurance.onboarding.domain.history.DecisionEventType;
import com.insurance.onboarding.domain.offer.InsuranceOffer;
import com.insurance.onboarding.domain.offer.InsuranceOfferRepository;
import com.insurance.onboarding.domain.proposal.Proposal;
import com.insurance.onboarding.domain.proposal.ProposalId;
import com.insurance.onboarding.domain.proposal.ProposalRepository;
import com.insurance.onboarding.domain.proposal.ProposalStatus;
import com.insurance.onboarding.domain.underwriting.UnderwritingCase;
import com.insurance.onboarding.domain.underwriting.UnderwritingCaseRepository;
import com.insurance.onboarding.domain.underwriting.UnderwritingFailureReason;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Owns underwriting writes. Each operation locks the proposal before reading its case.
 */
public class UnderwritingStateService {

    private static final Logger log = LoggerFactory.getLogger(UnderwritingStateService.class);

    private final ProposalRepository proposalRepository;
    private final UnderwritingCaseRepository caseRepository;
    private final SubmissionAssessmentDateResolver dateResolver;
    private final InsuranceOfferRepository offerRepository;
    private final InsuranceOfferFactory offerFactory;
    private final UnderwritingDecisionEvidenceMapper evidenceMapper;
    private final DecisionHistoryService historyService;
    private final Clock clock;

    public UnderwritingStateService(
            ProposalRepository proposalRepository,
            UnderwritingCaseRepository caseRepository,
            SubmissionAssessmentDateResolver dateResolver,
            InsuranceOfferRepository offerRepository,
            InsuranceOfferFactory offerFactory,
            UnderwritingDecisionEvidenceMapper evidenceMapper,
            DecisionHistoryService historyService,
            Clock clock
    ) {
        this.proposalRepository = Objects.requireNonNull(proposalRepository);
        this.caseRepository = Objects.requireNonNull(caseRepository);
        this.dateResolver = Objects.requireNonNull(dateResolver);
        this.offerRepository = Objects.requireNonNull(offerRepository);
        this.offerFactory = Objects.requireNonNull(offerFactory);
        this.evidenceMapper = Objects.requireNonNull(evidenceMapper);
        this.historyService = Objects.requireNonNull(historyService);
        this.clock = Objects.requireNonNull(clock);
    }

    @Transactional
    public Optional<UnderwritingAttemptContext> claim(ProposalId proposalId) {
        var lockedProposal = proposalRepository.findByIdForUpdate(Objects.requireNonNull(proposalId));

        if (lockedProposal.isEmpty() || lockedProposal.get().getStatus() != ProposalStatus.VALIDATED) {
            return Optional.empty();
        }

        var proposal = lockedProposal.get();
        requireUnclaimed(proposalId);

        var assessmentDate = dateResolver.resolve(proposalId);
        var now = OperationTime.nowAtLeast(clock, proposal.getUpdatedAt());
        var underwritingCase = UnderwritingCase.create(proposalId, now);

        proposal.startUnderwriting(now);
        proposalRepository.save(proposal);
        underwritingCase.startAttempt(now);
        var savedCase = caseRepository.save(underwritingCase);
        int attemptNumber = savedCase.getAttemptCount();

        historyService.record(proposalId, DecisionEventType.UNDERWRITING_ATTEMPT_STARTED, Map.of(
                "attemptNumber", attemptNumber,
                "assessmentDate", assessmentDate.toString(),
                "status", ProposalStatus.UNDER_UNDERWRITING.name()
        ), now);

        return Optional.of(new UnderwritingAttemptContext(
                proposalId, attemptNumber, proposal.getDetails(), assessmentDate, savedCase.getAttemptStartedAt()
        ));
    }

    @Transactional
    public boolean complete(UnderwritingAttemptContext context, UnderwritingComputationResult result) {
        if (!context.proposalId().equals(result.proposalId()) || context.attemptNumber() != result.attemptNumber()) {
            throw new IllegalArgumentException("Computation does not match the claimed attempt");
        }

        var proposalId = context.proposalId();
        var proposal = lockUnderwritingProposal(proposalId);

        if (proposal.isEmpty()) {
            return false;
        }

        var currentProposal = proposal.get();
        var underwritingCase = loadCase(proposalId);

        if (!matchesAttempt(currentProposal, underwritingCase, context)) {
            return false;
        }

        if (offerRepository.findByProposalId(proposalId).isPresent()) {
            throw new IllegalStateException("Active underwriting proposal already has an offer");
        }

        var assessment = result.assessment();

        if (assessment.assessedAt().isBefore(context.attemptStartedAt())) {
            throw new IllegalArgumentException("Assessment cannot precede attempt initiation");
        }
        Instant caseUpdateTime = operationTime(currentProposal, underwritingCase);
        Instant now = OperationTime.atLeast(caseUpdateTime, assessment.assessedAt());
        underwritingCase.completeAttempt(context.attemptNumber(), assessment);
        caseRepository.save(underwritingCase);

        InsuranceOffer savedOffer = null;

        if (assessment.isOfferEligible()) {
            InsuranceOffer offer = offerFactory.create(
                    proposalId, currentProposal.getDetails(), context.assessmentDate(), assessment, now
            );
            savedOffer = offerRepository.save(offer);
        }

        switch (assessment.decision()) {
            case ACCEPT -> currentProposal.recordAcceptance(now);
            case ACCEPT_WITH_TERMS -> currentProposal.recordAcceptanceWithTerms(now);
            case REFER_TO_UNDERWRITER -> currentProposal.recordReferral(now);
        }

        proposalRepository.save(currentProposal);

        historyService.record(proposalId, DecisionEventType.UNDERWRITING_ASSESSMENT_COMPLETED,
                evidenceMapper.assessmentEvidence(context, result), now);

        if (savedOffer != null) {
            historyService.record(proposalId, DecisionEventType.INSURANCE_OFFER_CREATED,
                    evidenceMapper.offerEvidence(savedOffer), now);
        }

        return true;
    }

    @Transactional
    public boolean fail(UnderwritingAttemptContext context, UnderwritingFailureReason reason) {
        Objects.requireNonNull(reason);
        var proposal = lockUnderwritingProposal(context.proposalId());

        if (proposal.isEmpty()) {
            return false;
        }

        var underwritingCase = loadCase(context.proposalId());

        if (!matchesAttempt(proposal.get(), underwritingCase, context)) {
            return false;
        }

        closeActiveAttempt(proposal.get(), underwritingCase, reason, "TECHNICAL_FAILURE");
        return true;
    }

    /**
     * Repairs stale claims in place. Returns true only when the normal dispatch path
     * should be offered an unclaimed validated proposal.
     */
    @Transactional
    public boolean recover(ProposalId proposalId, Instant interruptedCutoff, Instant inactiveCutoff) {
        Objects.requireNonNull(interruptedCutoff);
        Objects.requireNonNull(inactiveCutoff);
        var lockedProposal = proposalRepository.findByIdForUpdate(Objects.requireNonNull(proposalId));

        if (lockedProposal.isEmpty()) {
            return false;
        }

        var proposal = lockedProposal.get();

        if (proposal.getStatus() == ProposalStatus.VALIDATED) {
            requireUnclaimed(proposalId);
            return !proposal.getUpdatedAt().isAfter(inactiveCutoff);
        }

        if (proposal.getStatus() != ProposalStatus.UNDER_UNDERWRITING) {
            return false;
        }

        var underwritingCase = loadCase(proposalId);

        if (underwritingCase.isCompleted()) {
            throw new IllegalStateException("Active proposal has a completed underwriting case");
        }

        if (underwritingCase.hasActiveAttempt()) {
            if (!underwritingCase.getAttemptStartedAt().isAfter(interruptedCutoff)) {
                closeActiveAttempt(proposal, underwritingCase, UnderwritingFailureReason.INTERRUPTED_ATTEMPT,
                        "INTERRUPTED_ATTEMPT");
                log.info("Recovery prepared an interrupted underwriting attempt for pending status.");
            }
            return false;
        }

        if (!underwritingCase.getUpdatedAt().isAfter(inactiveCutoff)) {
            // Older releases could commit a failed attempt while keeping the proposal in progress.
            // Use its saved failure evidence and keep the original case and attempt count.
            var reason = underwritingCase.hasExhaustedAttempts()
                    ? "RECOVERY_EXHAUSTED_ATTEMPTS"
                    : "RECOVERY_INACTIVE_CASE";
            markPending(proposal, underwritingCase, reason, operationTime(proposal, underwritingCase));
            log.info("Recovery prepared an inactive underwriting case for pending status.");
        }
        return false;
    }

    private void closeActiveAttempt(
            Proposal proposal, UnderwritingCase underwritingCase, UnderwritingFailureReason reason, String pendingReason
    ) {
        var startedAt = underwritingCase.getAttemptStartedAt();
        var now = operationTime(proposal, underwritingCase);
        int attemptNumber = underwritingCase.getAttemptCount();
        underwritingCase.failAttempt(attemptNumber, reason, now);
        caseRepository.save(underwritingCase);

        historyService.record(proposal.getId(),
                DecisionEventType.UNDERWRITING_ATTEMPT_FAILED,
                Map.of(
                    "attemptNumber", attemptNumber,
                    "failureReason", reason.name(),
                    "attemptStartedAt", startedAt.toString(),
                    "failedAt", now.toString(),
                    "status", ProposalStatus.PENDING.name()
                ),
                now
        );
        markPending(proposal, underwritingCase, pendingReason, now);
    }

    private void markPending(Proposal proposal, UnderwritingCase underwritingCase, String reason, Instant now) {
        proposal.markUnderwritingPending(now);
        proposalRepository.save(proposal);

        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("previousStatus", ProposalStatus.UNDER_UNDERWRITING.name());
        evidence.put("status", ProposalStatus.PENDING.name());
        evidence.put("reason", reason);
        evidence.put("attemptCount", underwritingCase.getAttemptCount());

        if (underwritingCase.getLastFailure() != null) {
            evidence.put("lastFailureReason", underwritingCase.getLastFailure().reason().name());
        }

        historyService.record(proposal.getId(), DecisionEventType.UNDERWRITING_PENDING, evidence, now);
    }

    private Optional<Proposal> lockUnderwritingProposal(ProposalId proposalId) {
        return proposalRepository.findByIdForUpdate(proposalId)
                .filter(proposal -> proposal.getStatus() == ProposalStatus.UNDER_UNDERWRITING);
    }

    private void requireUnclaimed(ProposalId proposalId) {
        if (caseRepository.findByProposalId(proposalId).isPresent()) {
            throw new IllegalStateException("Validated proposal already has an underwriting case");
        }
    }

    private UnderwritingCase loadCase(ProposalId proposalId) {
        return caseRepository.findByProposalId(proposalId)
                .orElseThrow(() -> new IllegalStateException("Underwriting case is missing"));
    }

    private boolean matchesAttempt(
            Proposal proposal,
            UnderwritingCase underwritingCase,
            UnderwritingAttemptContext context
    ) {
        if (!underwritingCase.isCurrentAttempt(context.attemptNumber())
                || !context.attemptStartedAt().equals(underwritingCase.getAttemptStartedAt())) {
            return false;
        }
        if (!proposal.getDetails().equals(context.proposalDetails())) {
            throw new IllegalStateException("Proposal details changed during underwriting");
        }
        return true;
    }

    private Instant operationTime(Proposal proposal, UnderwritingCase underwritingCase) {
        Instant proposalTime = OperationTime.nowAtLeast(clock, proposal.getUpdatedAt());
        return OperationTime.atLeast(proposalTime, underwritingCase.getUpdatedAt());
    }
}
