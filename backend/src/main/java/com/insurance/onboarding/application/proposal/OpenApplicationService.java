package com.insurance.onboarding.application.proposal;

import com.insurance.onboarding.application.history
        .DecisionHistoryService;
import com.insurance.onboarding.domain.proposal.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;
import com.insurance.onboarding.application.error.ApplicationErrorReason;
import com.insurance.onboarding.application.error.ApplicationRequestException;

@Service
public class OpenApplicationService {

    private static final Logger log =
            LoggerFactory.getLogger(OpenApplicationService.class);

    private final ProposalRepository proposalRepository;
    private final DecisionHistoryService historyService;

    public OpenApplicationService(
            ProposalRepository proposalRepository,
            DecisionHistoryService historyService
    ) {
        this.proposalRepository = proposalRepository;
        this.historyService = historyService;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void prepareAccountForCreation(UUID userId, Instant now) {
        proposalRepository.findOpenId(userId).flatMap(proposalRepository::findByIdForUpdate)
                .ifPresent(proposal -> {
                    if (proposal.isDraftExpired(now)) {
                        proposal.expireDraft(now);
                        proposalRepository.save(proposal);
                        historyService.recordDraftExpiration(proposal.getId(), now);
                    } else if (!proposal.getStatus().isTerminal()) {
                        rejectOpenApplication();
                    }
                });
    }

    private void rejectOpenApplication() {
        log.info("New application blocked because this account already has an open application.");
        throw new ApplicationRequestException(ApplicationErrorReason.ACCOUNT_OPEN_PROPOSAL);
    }
}
