package com.insurance.onboarding.infrastructure.underwriting;

import com.insurance.onboarding.application.underwriting.UnderwritingRecoveryQuery;
import com.insurance.onboarding.application.underwriting.UnderwritingStateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.util.Optional;

public final class UnderwritingRecoveryScheduler {

    private static final Logger log = LoggerFactory.getLogger(UnderwritingRecoveryScheduler.class);

    private final UnderwritingRecoveryQuery query;
    private final UnderwritingStateService stateService;
    private final Optional<ProposalValidatedEventListener> dispatcher;
    private final UnderwritingRecoveryProperties properties;
    private final Clock clock;

    public UnderwritingRecoveryScheduler(
            UnderwritingRecoveryQuery query,
            UnderwritingStateService stateService,
            Optional<ProposalValidatedEventListener> dispatcher,
            UnderwritingRecoveryProperties properties,
            Clock clock
    ) {
        this.query = query;
        this.stateService = stateService;
        this.dispatcher = dispatcher;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(
            fixedDelayString = "${underwriting.recovery.scan-interval}",
            initialDelayString = "${underwriting.recovery.scan-interval}"
    )
    public void recover() {
        if (!properties.enabled() || Thread.currentThread().isInterrupted()) {
            return;
        }
        var now = clock.instant();
        var interruptedCutoff = now.minus(properties.interruptedAttemptThreshold());
        var inactiveCutoff = now.minus(properties.unstartedProposalThreshold());

        try {
            for (var proposalId : query.findCandidates(interruptedCutoff, inactiveCutoff, properties.batchSize())) {
                if (Thread.currentThread().isInterrupted()) {
                    return;
                }
                try {
                    if (stateService.recover(proposalId, interruptedCutoff, inactiveCutoff)
                            && !Thread.currentThread().isInterrupted()) {
                        dispatcher.ifPresent(listener -> {
                            log.info("Recovery found a validated application awaiting underwriting. Dispatching it.");
                            listener.dispatch(proposalId);
                        });
                    }
                } catch (RuntimeException failure) {
                    log.error("Underwriting recovery candidate failed; type={}", failure.getClass().getSimpleName());
                }
            }
        } catch (RuntimeException failure) {
            log.error("Underwriting recovery scan failed; type={}", failure.getClass().getSimpleName());
        }
    }
}
