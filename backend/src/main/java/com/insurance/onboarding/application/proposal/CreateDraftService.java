package com.insurance.onboarding.application.proposal;


import com.insurance.onboarding.application.history
        .DecisionHistoryService;
import com.insurance.onboarding.application.shared.OperationTime;
import com.insurance.onboarding.domain.history
        .DecisionEventType;
import com.insurance.onboarding.domain.proposal.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import com.insurance.onboarding.application.port.out.ApplicationReferenceGenerator;

@Service
public class CreateDraftService {

    private static final Logger logger =
            LoggerFactory.getLogger(CreateDraftService.class);

    private final ProposalRepository proposalRepository;
    private final ApplicationReferenceGenerator referenceGenerator;
    private final OpenApplicationService openApplicationService;
    private final DecisionHistoryService historyService;

    public CreateDraftService(
            ProposalRepository proposalRepository,
            ApplicationReferenceGenerator referenceGenerator,
            OpenApplicationService openApplicationService,
            DecisionHistoryService historyService
    ) {
        this.proposalRepository = proposalRepository;
        this.referenceGenerator = referenceGenerator;
        this.openApplicationService = openApplicationService;
        this.historyService = historyService;
    }

    /**
     * Saves the draft, its owner and its reference in one transaction.
     */
    @Transactional
    public CreateDraftResult execute(UUID userId, CreateDraftCommand command) {

        ProposalDetails details = command.toProposalDetails();
        ProposalInputValidator.validate(details);

        Instant now = OperationTime.now();

        openApplicationService.prepareAccountForCreation(userId, now);

        Proposal proposal = Proposal.createDraft(
                ProposalId.generate(),
                details,
                now
        );

        String reference = referenceGenerator.generate();
        proposalRepository.insert(proposal, userId, reference);

        historyService.record(
                proposal.getId(),
                DecisionEventType.DRAFT_CREATED,
                Map.of("status", ProposalStatus.DRAFT.name()),
                now
        );

        logger.debug(
                "Draft checks passed. Draft and new reference prepared for commit (proposal {}).",
                proposal.getId().value()
        );

        return new CreateDraftResult(
                reference,
                proposal.getStatus(),
                proposal.getCreatedAt()
        );
    }
}
