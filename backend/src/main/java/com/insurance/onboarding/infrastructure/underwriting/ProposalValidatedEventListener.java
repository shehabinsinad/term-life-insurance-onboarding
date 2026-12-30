package com.insurance.onboarding.infrastructure.underwriting;

import com.insurance.onboarding.application.proposal.ProposalValidatedEvent;
import com.insurance.onboarding.application.underwriting.UnderwritingProcessingService;
import com.insurance.onboarding.domain.proposal.ProposalId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Dispatches underwriting work only after a successful
 * proposal submission transaction commits.
 */
public class ProposalValidatedEventListener {

    private static final Logger log =
            LoggerFactory.getLogger(ProposalValidatedEventListener.class);

    private final Executor underwritingExecutor;
    private final UnderwritingProcessingService processingService;

    public ProposalValidatedEventListener(
            Executor underwritingExecutor,
            UnderwritingProcessingService processingService
    ) {

        this.underwritingExecutor =
                Objects.requireNonNull(underwritingExecutor);

        this.processingService =
                Objects.requireNonNull(processingService);
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = false
    )
    public void onProposalValidated(ProposalValidatedEvent event) {
        ProposalId proposalId = Objects.requireNonNull(event).proposalId();
        log.info("Validated submission saved. Dispatching underwriting.");
        dispatch(proposalId);
    }

    public void dispatch(ProposalId proposalId) {

        try {
            long queuedAt = System.nanoTime();
            underwritingExecutor.execute(
                    () -> {
                        log.debug("Underwriting worker started on {} after {} ms in the queue (proposal {}).",
                                Thread.currentThread().getName(),
                                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - queuedAt), proposalId.value());
                        process(proposalId);
                    }
            );

        } catch (RejectedExecutionException exception) {

            /*
             * Submission is already committed.
             *
             * A full or shutting-down executor must not
             * invalidate the applicant's submission.
             * Scheduled recovery can discover the proposal.
             */
            log.warn(
                    "Underwriting worker could not accept this request. The saved application remains eligible for recovery."
            );
        }
    }

    private void process(ProposalId proposalId) {

        if (Thread.currentThread().isInterrupted()) {
            return;
        }

        try {

            processingService.process(proposalId);

        } catch (RuntimeException exception) {

            /*
             * Preserve persisted workflow state for
             * subsequent scheduled recovery.
             *
             * Do not expose sensitive exception messages.
             */
            log.error(
                    "Underwriting stopped unexpectedly ({}). The recovery scan will check eligible work.",
                    exception.getClass().getSimpleName()
            );
        }
    }
}
