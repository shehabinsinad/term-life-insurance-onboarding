package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.proposal.ProposalId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * Runs one claimed assessment. Only the state service opens write transactions.
 */
public class UnderwritingProcessingService {

    private static final Logger log = LoggerFactory.getLogger(UnderwritingProcessingService.class);
    private final UnderwritingStateService stateService;
    private final UnderwritingComputationService computationService;

    public UnderwritingProcessingService(
            UnderwritingStateService stateService,
            UnderwritingComputationService computationService
    ) {
        this.stateService = Objects.requireNonNull(stateService);
        this.computationService = Objects.requireNonNull(computationService);
    }

    @Transactional(propagation = Propagation.NEVER)
    public void process(ProposalId proposalId) {

        long started = System.nanoTime();
        var claim = stateService.claim(proposalId);

        if (claim.isEmpty()) {
            return;
        }

        var attempt = claim.get();
        long claimed = System.nanoTime();

        log.debug("Underwriting claim committed in {} ms (proposal {}).",
                TimeUnit.NANOSECONDS.toMillis(claimed - started), proposalId.value());

        UnderwritingComputationResult result;
        long computing = System.nanoTime();

        try {
            result = computationService.compute(attempt);
        } catch (MlRiskEstimationException failure) {
            long persistingFailure = System.nanoTime();
            boolean pendingCommitted = stateService.fail(attempt, failure.reason());
            long failed = System.nanoTime();

            if (pendingCommitted) {
                log.warn("AI prediction could not be used ({}). Application moved to pending.", failure.reason());

            } else {
                log.debug("AI prediction failed ({}), but the application had already moved on (proposal {}).",
                        failure.reason(), proposalId.value());
            }
            log.debug("Failed assessment took {} ms. Pending-state check and update took {} ms (proposal {}).",
                    TimeUnit.NANOSECONDS.toMillis(persistingFailure - computing),
                    TimeUnit.NANOSECONDS.toMillis(failed - persistingFailure), proposalId.value());
            return;
        }

        // Persistence failures escape this call after rollback for abandoned-work recovery.
        long computed = System.nanoTime();
        boolean committed = stateService.complete(attempt, result);
        long completed = System.nanoTime();

        if (committed) {
            String outcome = switch (result.assessment().decision()) {
                case ACCEPT -> "Standard insurance offer created.";
                case ACCEPT_WITH_TERMS -> "Insurance offer with additional terms created.";
                case REFER_TO_UNDERWRITER -> "Application referred to a manual underwriter.";
            };
            log.info("Underwriting completed. {}", outcome);

        } else {
            log.debug("Underwriting result ignored because the application had already moved on (proposal {}).",
                    proposalId.value());
        }

        log.debug("Assessment took {} ms. Completion transaction took {} ms. Worker ran for {} ms (proposal {}).",
                TimeUnit.NANOSECONDS.toMillis(computed - computing),
                TimeUnit.NANOSECONDS.toMillis(completed - computed),
                TimeUnit.NANOSECONDS.toMillis(completed - started), proposalId.value());
    }
}
