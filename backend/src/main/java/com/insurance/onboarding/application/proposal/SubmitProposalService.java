package com.insurance.onboarding.application.proposal;


import com.insurance.onboarding.application.history
        .DecisionHistoryService;
import com.insurance.onboarding.application.shared.OperationTime;
import com.insurance.onboarding.domain.history
        .DecisionEventType;
import com.insurance.onboarding.domain.proposal.*;
import com.insurance.onboarding.domain.proposal.validation.RawProposalInput;
import com.insurance.onboarding.domain.proposal.validation.ValidationError;
import com.insurance.onboarding.domain.proposal.validation.ValidationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import com.insurance.onboarding.application.port.out.ApplicationReferenceGenerator;

@Service
public class SubmitProposalService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    SubmitProposalService.class);

    private final ProposalRepository proposalRepository;
    private final ProposalValidationService validationService;
    private final OpenApplicationService openApplicationService;
    private final ProposalAccessService proposalAccessService;
    private final ApplicationReferenceGenerator referenceGenerator;
    private final DecisionHistoryService historyService;
    private final ApplicationEventPublisher eventPublisher;

    public SubmitProposalService(
            ProposalRepository proposalRepository,
            ProposalValidationService validationService,
            OpenApplicationService openApplicationService,
            ProposalAccessService proposalAccessService,
            ApplicationReferenceGenerator referenceGenerator,
            DecisionHistoryService historyService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.proposalRepository = proposalRepository;
        this.validationService = validationService;
        this.openApplicationService = openApplicationService;
        this.proposalAccessService = proposalAccessService;
        this.referenceGenerator = referenceGenerator;
        this.historyService = historyService;
        this.eventPublisher = Objects.requireNonNull(eventPublisher);
    }

    /**
     * Submits an application that has not previously
     * been saved as a draft.
     */
    @Transactional
    public SubmissionResult submitNew(
            UUID userId,
            CreateDraftCommand command
    ) {
        Instant now = OperationTime.now();
        LocalDate assessmentDate = ProposalValidationService.assessmentDate(now);

        RawProposalInput rawInput = command.toRawProposalInput();
        boolean usableIdentity =
                validationService.hasUsableIdentity(rawInput.applicantDetails(), assessmentDate);
        ValidationResult validation =
                validateForSubmission(rawInput, assessmentDate);

        // A proposal cannot be persisted without usable
        // identification or details that cannot be stored.
        if (!usableIdentity
                || hasStorageErrors(validation)) {

            return new SubmissionResult(
                    null,
                    null,
                    false,
                    validation.errors()
            );
        }

        ProposalDetails details =
                command.toProposalDetails();

        Proposal proposal = Proposal.createDraft(
                ProposalId.generate(),
                details,
                now
        );

        applySubmissionOutcome(
                proposal,
                validation,
                now
        );

        openApplicationService.prepareAccountForCreation(userId, now);
        String reference = referenceGenerator.generate();
        proposalRepository.insert(proposal, userId, reference);

        recordSubmissionHistory(
                proposal,
                rawInput,
                validation,
                assessmentDate,
                now
        );

        publishValidatedEvent(proposal);

        return new SubmissionResult(
                reference,
                proposal.getStatus(),
                true,
                validation.errors()
        );
    }

    /**
     * Submits an existing saved draft using the latest
     * information entered by the applicant.
     */
    @Transactional
    public SubmissionResult submitExisting(
            UUID userId,
            String reference,
            CreateDraftCommand command
    ) {

        Proposal proposal =
                proposalAccessService.findAuthorizedProposalForUpdate(userId, reference);

        Instant now = OperationTime.nowAtLeast(proposal.getUpdatedAt());

        ensureSubmittableDraft(proposal, now);

        LocalDate assessmentDate = ProposalValidationService.assessmentDate(now);
        RawProposalInput rawInput = command.toRawProposalInput();
        boolean usableIdentity =
                validationService.hasUsableIdentity(rawInput.applicantDetails(), assessmentDate);
        ValidationResult validation =
                validateForSubmission(rawInput, assessmentDate);

        // Do not overwrite valid persisted identification
        // with unusable applicant information.
        if (!usableIdentity || hasStorageErrors(validation)) {
            return new SubmissionResult(
                    reference,
                    proposal.getStatus(),
                    false,
                    validation.errors()
            );
        }

        ProposalDetails updatedDetails =
                command.toProposalDetails();

        proposal.updateDraft(
                updatedDetails,
                now
        );

        applySubmissionOutcome(
                proposal,
                validation,
                now
        );

        proposalRepository.save(proposal);

        recordSubmissionHistory(
                proposal,
                rawInput,
                validation,
                assessmentDate,
                now
        );

        publishValidatedEvent(proposal);

        return new SubmissionResult(
                reference,
                proposal.getStatus(),
                true,
                validation.errors()
        );
    }

    private ValidationResult validateForSubmission(
            RawProposalInput rawInput,
            LocalDate assessmentDate
    ) {

        log.debug("Starting business validation and submission checks.");
        ValidationResult businessResult = validationService.validateBusinessRules(rawInput, assessmentDate);

        List<ValidationError> errors =
                new ArrayList<>(businessResult.errors());

        errors.addAll(
                ProposalInputValidator.collectErrors(rawInput)
        );

        if (errors.isEmpty()) {
            log.info("Business validation and submission checks passed.");
        } else {
            log.info("Submission checks found {} issue(s).", errors.size());
            if (log.isDebugEnabled()) {
                log.debug("Violated rule codes: {}.", errors.stream().map(ValidationError::ruleCode).distinct().toList());
            }
        }
        return new ValidationResult(
                errors,
                businessResult.age(),
                businessResult.bodyMassIndex()
        );
    }

    private boolean hasStorageErrors(ValidationResult validation) {
        return validation.errors().stream()
                .anyMatch(error ->
                        ProposalInputValidator.ERROR_CODE
                                .equals(error.ruleCode()));
    }

    private void ensureSubmittableDraft(
            Proposal proposal,
            Instant now
    ) {

        if (proposal.getStatus() != ProposalStatus.DRAFT) {
            throw new InvalidProposalOperationException(
                    "Only a draft application can be submitted."
            );
        }

        if (proposal.isDraftExpired(now)) {
            throw new InvalidProposalOperationException(
                    "An expired draft cannot be submitted."
            );
        }
    }

    private void applySubmissionOutcome(
            Proposal proposal,
            ValidationResult validation,
            Instant now
    ) {

        proposal.submit(now);

        if (validation.isValid()) {
            proposal.recordValidationPassed(now);
        } else {
            proposal.recordValidationFailed(now);
        }
    }

    /**
     * Preserves the submitted information and its corresponding
     * validation outcome within the submission transaction.
     */
    private void recordSubmissionHistory(
            Proposal proposal,
            RawProposalInput rawInput,
            ValidationResult validation,
            LocalDate assessmentDate,
            Instant now
    ) {

        historyService.record(
                proposal.getId(),
                DecisionEventType.SUBMITTED,
                Map.of(
                        "status",
                        ProposalStatus.SUBMITTED.name(),

                        "submittedInformation",
                        rawInput
                ),
                now
        );

        DecisionEventType validationEvent =
                validation.isValid()
                        ? DecisionEventType.VALIDATION_PASSED
                        : DecisionEventType.VALIDATION_FAILED;

        historyService.record(
                proposal.getId(),
                validationEvent,
                Map.of(
                        "status",
                        proposal.getStatus().name(),

                        "assessmentDate", assessmentDate.toString(),

                        "errors",
                        validation.errors()
                ),
                now
        );
    }

    /**
     * Registers underwriting initiation for proposals
     * that successfully passed submission validation.
     */
    private void publishValidatedEvent(Proposal proposal) {

        if (proposal.getStatus() == ProposalStatus.VALIDATED) {

            log.debug("Publishing the validated event before commit (proposal {}).",
                    proposal.getId().value());
            eventPublisher.publishEvent(
                    new ProposalValidatedEvent(
                            proposal.getId()
                    )
            );
        }
    }
}
