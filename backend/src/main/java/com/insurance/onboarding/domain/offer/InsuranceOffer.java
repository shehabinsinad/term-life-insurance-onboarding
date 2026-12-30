package com.insurance.onboarding.domain.offer;

import com.insurance.onboarding.domain.pricing.PremiumBreakdown;
import com.insurance.onboarding.domain.proposal.ProposalId;
import com.insurance.onboarding.domain.underwriting.UnderwritingAssessment;

import java.time.Instant;
import java.util.Objects;

/**
 * Aggregate root representing the insurance terms offered
 * to an applicant following successful underwriting.
 *
 * The approved terms remain immutable throughout the
 * offer lifecycle.
 */
public final class InsuranceOffer {

    private final InsuranceOfferId id;
    private final ProposalId proposalId;
    private final InsuranceOfferTerms terms;
    private InsuranceOfferStatus status;
    private final Instant createdAt;
    private Instant updatedAt;
    private Instant respondedAt;

    /**
     * Persistence version used for optimistic concurrency
     * control. A new aggregate has no persisted version.
     */
    private final Long version;

    private InsuranceOffer(
            InsuranceOfferId id,
            ProposalId proposalId,
            InsuranceOfferTerms terms,
            InsuranceOfferStatus status,
            Instant createdAt,
            Instant updatedAt,
            Instant respondedAt,
            Long version
    ) {

        this.id = Objects.requireNonNull(id, "Insurance offer ID is required");
        this.proposalId = Objects.requireNonNull(proposalId, "Proposal ID is required");
        this.terms = Objects.requireNonNull(terms, "Insurance offer terms are required");
        this.status = Objects.requireNonNull(status, "Insurance offer status is required");
        this.createdAt = Objects.requireNonNull(createdAt, "Offer creation time is required");
        this.updatedAt = Objects.requireNonNull(updatedAt, "Offer update time is required");
        this.respondedAt = respondedAt;
        this.version = version;

        validateState();
    }

    /**
     * Creates an open offer from an eligible completed
     * underwriting assessment and its calculated premium.
     */
    public static InsuranceOffer create(
            InsuranceOfferId id,
            ProposalId proposalId,
            UnderwritingAssessment assessment,
            PremiumBreakdown premiumBreakdown,
            Instant now
    ) {

        InsuranceOfferTerms terms = InsuranceOfferTerms.from(assessment, premiumBreakdown);

        return new InsuranceOffer(
                id,
                proposalId,
                terms,
                InsuranceOfferStatus.OPEN,
                now,
                now,
                null,
                null
        );
    }

    /**
     * Reconstructs a persisted aggregate without generating
     * a new offer or repeating a business transition.
     */
    public static InsuranceOffer reconstitute(
            InsuranceOfferId id,
            ProposalId proposalId,
            InsuranceOfferTerms terms,
            InsuranceOfferStatus status,
            Instant createdAt,
            Instant updatedAt,
            Instant respondedAt,
            Long version
    ) {

        Objects.requireNonNull(version, "Persisted offer version is required");

        return new InsuranceOffer(
                id,
                proposalId,
                terms,
                status,
                createdAt,
                updatedAt,
                respondedAt,
                version
        );
    }

    public void accept(Instant now) {
        transitionTo(InsuranceOfferStatus.ACCEPTED, now);
    }

    public void reject(Instant now) {
        transitionTo(InsuranceOfferStatus.REJECTED, now);
    }

    /**
     * Closes an outstanding offer when the associated
     * proposal is withdrawn.
     */
    public void withdraw(Instant now) {
        transitionTo(InsuranceOfferStatus.WITHDRAWN, now);
    }

    private void transitionTo(
            InsuranceOfferStatus targetStatus,
            Instant now
    ) {

        requireOpen();

        Objects.requireNonNull(now, "Offer operation time is required");

        if (now.isBefore(updatedAt)) {
            throw new IllegalArgumentException(
                    "Offer operation time cannot precede the last update"
            );
        }

        this.status = targetStatus;
        this.updatedAt = now;

        // Withdrawal is not an explicit accept/reject response.
        this.respondedAt = targetStatus == InsuranceOfferStatus.ACCEPTED
                || targetStatus == InsuranceOfferStatus.REJECTED
                ? now
                : null;
    }

    private void requireOpen() {
        if (status != InsuranceOfferStatus.OPEN) {
            throw new InvalidInsuranceOfferOperationException(
                    "Only an open insurance offer can be modified"
            );
        }
    }

    /**
     * Protects aggregate invariants during both creation
     * and persistence reconstruction.
     */
    private void validateState() {
        if (updatedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException(
                    "Offer update time cannot precede creation time"
            );
        }

        if (version != null && version < 0) {
            throw new IllegalArgumentException(
                    "Offer version cannot be negative"
            );
        }

        if (status == InsuranceOfferStatus.OPEN) {
            if (respondedAt != null) {
                throw new IllegalArgumentException(
                        "An open offer cannot have a response time"
                );
            }

            if (!createdAt.equals(updatedAt)) {
                throw new IllegalArgumentException(
                        "An open offer cannot have lifecycle updates"
                );
            }
        }

        if (status == InsuranceOfferStatus.ACCEPTED
                || status == InsuranceOfferStatus.REJECTED) {

            if (respondedAt == null) {
                throw new IllegalArgumentException(
                        "A responded offer requires a response time"
                );
            }

            if (!respondedAt.equals(updatedAt)) {
                throw new IllegalArgumentException(
                        "Response time must match the offer update time"
                );
            }
        }

        if (status == InsuranceOfferStatus.WITHDRAWN
                && respondedAt != null) {
            throw new IllegalArgumentException(
                    "A withdrawn offer cannot have an accept/reject response"
            );
        }
    }

    public boolean isOpen() {
        return status == InsuranceOfferStatus.OPEN;
    }

    public boolean isAccepted() {
        return status == InsuranceOfferStatus.ACCEPTED;
    }

    public InsuranceOfferId id() {
        return id;
    }

    public ProposalId proposalId() {
        return proposalId;
    }

    public InsuranceOfferTerms terms() {
        return terms;
    }

    public InsuranceOfferStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public Instant respondedAt() {
        return respondedAt;
    }

    public Long version() {
        return version;
    }
}