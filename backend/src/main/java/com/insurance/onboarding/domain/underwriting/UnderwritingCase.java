package com.insurance.onboarding.domain.underwriting;

import com.insurance.onboarding.domain.proposal.ProposalId;

import java.time.Instant;
import java.util.Objects;

/**
 * Aggregate root responsible for underwriting attempts
 * and the completed assessment of a single proposal.
 *
 * Proposal owns the overall application lifecycle.
 */
public final class UnderwritingCase {

    // Historical storage limit. The application only automatically claims a new case once.
    public static final int MAX_ATTEMPTS = 3;
    private final ProposalId proposalId;
    private final Instant createdAt;

    /*
     * Null identifies a new, unpersisted aggregate.
     * Existing aggregates retain their loaded version.
     */
    private final Long version;
    private int attemptCount;
    private Instant attemptStartedAt;
    private UnderwritingFailure lastFailure;
    private UnderwritingAssessment assessment;
    private Instant updatedAt;

    private UnderwritingCase(
            ProposalId proposalId,
            Instant createdAt,
            Long version
    ) {

        this.proposalId = Objects.requireNonNull(
                proposalId,
                "Proposal ID is required"
        );

        this.createdAt = Objects.requireNonNull(
                createdAt,
                "Creation timestamp is required"
        );

        this.updatedAt = createdAt;
        this.version = version;
        this.attemptCount = 0;
    }

    public static UnderwritingCase create(
            ProposalId proposalId,
            Instant now
    ) {

        return new UnderwritingCase(
                proposalId,
                now,
                null
        );
    }

    /**
     * Restores previously persisted underwriting state
     * without executing new business operations.
     */
    public static UnderwritingCase reconstitute(
            ProposalId proposalId,
            int attemptCount,
            Instant attemptStartedAt,
            UnderwritingFailure lastFailure,
            UnderwritingAssessment assessment,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {

        UnderwritingCase underwritingCase =
                new UnderwritingCase(
                        proposalId,
                        createdAt,
                        Objects.requireNonNull(
                                version,
                                "Persisted version is required"
                        )
                );

        underwritingCase.attemptCount = attemptCount;
        underwritingCase.attemptStartedAt = attemptStartedAt;
        underwritingCase.lastFailure = lastFailure;
        underwritingCase.assessment = assessment;

        underwritingCase.updatedAt =
                Objects.requireNonNull(
                        updatedAt,
                        "Update timestamp is required"
                );

        underwritingCase.validateRestoredState();

        return underwritingCase;
    }

    /**
     * Validates the structural consistency of persisted
     * state before allowing further domain operations.
     */
    private void validateRestoredState() {

        if (version < 0) {
            throw new IllegalArgumentException(
                    "Persisted version cannot be negative."
            );
        }

        if (attemptCount < 0 || attemptCount > MAX_ATTEMPTS) {

            throw new IllegalArgumentException(
                    "Invalid persisted attempt count."
            );
        }

        if (updatedAt.isBefore(createdAt)) {

            throw new IllegalArgumentException(
                    "Update timestamp cannot precede creation."
            );
        }

        if (attemptCount == 0
                && (attemptStartedAt != null
                || lastFailure != null
                || assessment != null)) {

            throw new IllegalArgumentException(
                    "A new case cannot contain attempt results."
            );
        }

        if (attemptStartedAt != null) {

            if (assessment != null) {
                throw new IllegalArgumentException(
                        "Completed underwriting cannot "
                                + "contain an active attempt."
                );
            }

            validateStoredTimestamp(attemptStartedAt);
        }

        if (lastFailure != null) {

            if (lastFailure.attemptNumber() > attemptCount) {
                throw new IllegalArgumentException(
                        "Failure references an unknown attempt."
                );
            }

            validateStoredTimestamp(lastFailure.occurredAt());

            if (hasActiveAttempt()) {

                if (lastFailure.attemptNumber()
                        >= attemptCount
                        || lastFailure.occurredAt()
                        .isAfter(attemptStartedAt)) {

                    throw new IllegalArgumentException(
                            "Failure must precede " + "the active attempt."
                    );
                }
            }
        }

        if (assessment != null) {

            validateStoredTimestamp(assessment.assessedAt());

            if (lastFailure != null
                    && (lastFailure.attemptNumber()
                    >= attemptCount
                    || lastFailure.occurredAt()
                    .isAfter(assessment.assessedAt()))) {

                throw new IllegalArgumentException(
                        "Failure must precede " + "the completed assessment."
                );
            }
        }

        if (attemptCount > 0
                && !hasActiveAttempt()
                && !isCompleted()) {

            if (lastFailure == null
                    || lastFailure.attemptNumber()
                    != attemptCount) {

                throw new IllegalArgumentException(
                        "Inactive unsuccessful attempt " + "must contain its failure."
                );
            }
        }

        /*
         * Starting attempt two or three requires
         * failure of the immediately preceding attempt.
         */
        if (attemptCount > 1 && (hasActiveAttempt() || isCompleted())) {

            if (lastFailure == null
                    || lastFailure.attemptNumber()
                    != attemptCount - 1) {

                throw new IllegalArgumentException(
                        "Previous attempt failure is missing."
                );
            }
        }
    }

    private void validateStoredTimestamp(Instant timestamp) {

        if (timestamp.isBefore(createdAt)
                || timestamp.isAfter(updatedAt)) {

            throw new IllegalArgumentException(
                    "Persisted timestamp is outside " + "the aggregate lifetime."
            );
        }
    }

    /**
     * Starts a new assessment attempt and returns its
     * identifier for subsequent result correlation.
     */
    public int startAttempt(Instant now) {

        validateTimestamp(now);

        if (isCompleted()) {

            throw new InvalidUnderwritingOperationException(
                    "Underwriting assessment is already completed."
            );
        }

        if (hasActiveAttempt()) {

            throw new InvalidUnderwritingOperationException(
                    "An underwriting attempt is already active."
            );
        }

        if (hasExhaustedAttempts()) {

            throw new InvalidUnderwritingOperationException(
                    "Maximum underwriting attempts reached."
            );
        }

        attemptCount++;
        attemptStartedAt = now;
        updatedAt = now;

        return attemptCount;
    }

    /**
     * Completes only the currently active attempt.
     * Stale and duplicate results are ignored.
     */
    public boolean completeAttempt(
            int attemptNumber,
            UnderwritingAssessment result
    ) {

        if (!isCurrentAttempt(attemptNumber)) {
            return false;
        }

        Objects.requireNonNull(
                result,
                "Underwriting assessment is required"
        );

        validateTimestamp(result.assessedAt());

        assessment = result;
        attemptStartedAt = null;
        updatedAt = result.assessedAt();

        return true;
    }

    /**
     * Records a controlled technical failure for
     * the currently active attempt.
     */
    public boolean failAttempt(
            int attemptNumber,
            UnderwritingFailureReason reason,
            Instant now
    ) {

        if (!isCurrentAttempt(attemptNumber)) {
            return false;
        }

        validateTimestamp(now);

        UnderwritingFailure failure =
                new UnderwritingFailure(
                        attemptNumber,
                        reason,
                        now
                );

        lastFailure = failure;
        attemptStartedAt = null;
        updatedAt = now;

        return true;
    }

    public boolean isCurrentAttempt(int attemptNumber) {

        return hasActiveAttempt()
                && !isCompleted()
                && attemptCount == attemptNumber;
    }

    public boolean hasActiveAttempt() {
        return attemptStartedAt != null;
    }

    public boolean isCompleted() {
        return assessment != null;
    }

    public boolean hasExhaustedAttempts() {
        return attemptCount >= MAX_ATTEMPTS;
    }

    public boolean canStartAttempt() {
        return !isCompleted()
                && !hasActiveAttempt()
                && !hasExhaustedAttempts();
    }

    private void validateTimestamp(Instant now) {

        Objects.requireNonNull(
                now,
                "Operation timestamp is required"
        );

        if (now.isBefore(updatedAt)) {

            throw new IllegalArgumentException(
                    "Operation timestamp cannot precede "
                            + "the previous operation."
            );
        }
    }

    public ProposalId getProposalId() {
        return proposalId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public Instant getAttemptStartedAt() {
        return attemptStartedAt;
    }

    public UnderwritingFailure getLastFailure() {
        return lastFailure;
    }

    public UnderwritingAssessment getAssessment() {
        return assessment;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}
