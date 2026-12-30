# Underwriting workflow

**ID** UW · **Status** Implemented · **Dependencies** [VAL](04-business-validation.md), [ML](06-ml-risk-assessment.md), [OFFER](07-premium-and-offer.md), [DATA](10-data-integrity-and-concurrency.md)

## Purpose, scope and actors

The background worker assesses a committed validated proposal. The owner observes the outcome through the normal detail view. Referral hand-off is recorded. The prototype has no underwriting staff workflow or automatic inference retry.

## Requirements and rules

- **UW-FR-01** A rolled-back or invalid submission shall not dispatch underwriting. Committed validated work shall be eligible for asynchronous dispatch.
- **UW-FR-02** At most one worker shall claim a validated proposal. Mandatory medical rules shall be evaluated before calling ML.
- **UW-FR-03** Completion shall atomically persist assessment, proposal outcome, history and any eligible offer. A recognized unusable estimate shall produce PENDING without an offer.
- **UW-FR-04** Recovery shall redispatch unclaimed work and close abandoned active claims to PENDING. Late results shall not overwrite newer state.

Mandatory referrals are current terminal illness, cancer diagnosed/treated within 24 months, heart attack within 24 months, stroke within 24 months, and current end-stage organ failure. These are distinct declarations. Validation consistency rules apply before referral.

## Flow, contract and errors

1. Submission records validation and publishes `ProposalValidatedEvent` with proposal ID. The listener enqueues only after database commit.
2. Claim takes a proposal row lock, checks VALIDATED, persists UNDER_UNDERWRITING, opens the case and records the attempt. Context holds proposal ID, attempt number/start time, details and original assessment date.
3. Compute outside a transaction. Mandatory referral bypasses ML. Otherwise, call [ML](06-ml-risk-assessment.md) once and evaluate Java [offer rules](07-premium-and-offer.md). Work enters the completion transaction only after computation.
4. Finish locks the proposal again, checks the active attempt and commits case, state, history and any offer together. Technical failure closes the matching attempt to PENDING. A withdrawn or already repaired proposal ignores late results. Failed persistence rolls back completion.
5. The in-process queue may reject work. Default recovery scans every 30 seconds with a batch of 20, considers unstarted validated work after 30 seconds and interrupted claims after 60 seconds. Legacy inactive/exhausted claims can be repaired to PENDING. Recovery does not send a second prediction for an already claimed application.

The persisted case still accepts historical attempt counts up to three. The active automatic workflow claims a new case once. That storage limit is for compatibility.

Owner detail polling reads the saved view. Referral and pending return general messages without internal scores or failure evidence. Offers and applicant-visible history follow [OFFER](07-premium-and-offer.md) and [LIFE](09-application-lifecycle.md).

## Acceptance and traceability

- Given an injected rollback of submission history, when the request ends, then the after-commit worker is not dispatched.
- Given concurrent dispatch of the same validated proposal, when workers run, then one claim and at most one prediction occur.
- Given a mandatory declaration, when processed, then referral is recorded with no ML invocation.
- Given a gateway failure, when Java handles it, then the case becomes PENDING without a score or offer.
- Given withdrawal during computation, when the old result returns, then WITHDRAWN is preserved.

[Listener](../backend/src/main/java/com/insurance/onboarding/infrastructure/underwriting/ProposalValidatedEventListener.java), [worker](../backend/src/main/java/com/insurance/onboarding/application/underwriting/UnderwritingProcessingService.java), [transaction service](../backend/src/main/java/com/insurance/onboarding/application/underwriting/UnderwritingStateService.java), [workflow tests](../backend/src/test/java/com/insurance/onboarding/integration/UnderwritingWorkflowIntegrationTest.java), [recovery tests](../backend/src/test/java/com/insurance/onboarding/integration/UnderwritingRecoveryIntegrationTest.java), [concurrency tests](../backend/src/test/java/com/insurance/onboarding/integration/ApplicationConcurrencyIntegrationTest.java).
