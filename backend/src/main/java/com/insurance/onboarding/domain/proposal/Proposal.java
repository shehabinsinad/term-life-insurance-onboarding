package com.insurance.onboarding.domain.proposal;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Aggregate root responsible for protecting the proposal's
 * lifecycle and declared application information.
 *
 * A proposal retains its identity even when its details change.
 */
public class Proposal {

    private static final Duration DRAFT_VALIDITY = Duration.ofDays(30);

    private final ProposalId id;
    private ProposalDetails details;
    private ProposalStatus status;

    private final Instant createdAt;
    private Instant updatedAt;

    private Proposal(
            ProposalId id,
            ApplicantDetails applicantDetails,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id);
        this.details = new ProposalDetails(applicantDetails);

        this.createdAt = Objects.requireNonNull(createdAt);
        this.updatedAt = createdAt;
        this.status = ProposalStatus.DRAFT;
    }

    // New proposals must begin their lifecycle as drafts.
    public static Proposal createDraft(
            ProposalId id,
            ApplicantDetails applicantDetails,
            Instant createdAt
    ) {
        return new Proposal(id, applicantDetails, createdAt);
    }

    /**
     * Restores a previously persisted proposal without executing
     * the business operation of creating a new draft.
     */
    public static Proposal restore(
            ProposalId id,
            ApplicantDetails applicantDetails,
            ProposalStatus status,
            Instant createdAt,
            Instant updatedAt
    ) {
        Proposal proposal = new Proposal(id, applicantDetails, createdAt);
        proposal.status = Objects.requireNonNull(status);
        proposal.validateOperationTime(updatedAt);
        proposal.updatedAt = updatedAt;

        return proposal;
    }

    public void updateDraft(
            ProposalDetails details,
            Instant now
    ) {
        requireStatus(ProposalStatus.DRAFT);
        validateOperationTime(now);

        if (isDraftExpired(now)) {
            throw new InvalidProposalOperationException("An expired draft cannot be updated");
        }

        this.details = Objects.requireNonNull(details);
        this.updatedAt = now;
    }

    public void updateDraft(
            ApplicantDetails applicantDetails,
            Instant now
    ) {
        updateDraft(
                new ProposalDetails(
                        applicantDetails,
                        details.coverageRequirements(),
                        details.healthDeclaration(),
                        details.lifestyleDeclaration(),
                        details.consentDeclaration(),
                        details.seriousMedicalDeclaration()
                ),
                now
        );
    }

    /**
     * Draft validity is measured from the last successful save,
     * rather than the original creation date.
     */
    public boolean isDraftExpired(Instant now) {
        return isDraftExpired(status, updatedAt, now);
    }

    public static boolean isDraftExpired(ProposalStatus status, Instant updatedAt, Instant now) {

        Objects.requireNonNull(
                now,
                "Assessment time is required"
        );

        return status == ProposalStatus.DRAFT
                && !now.isBefore(updatedAt.plus(DRAFT_VALIDITY));
    }

    public void expireDraft(Instant now) {

        validateOperationTime(now);

        if (!isDraftExpired(now)) {
            throw new InvalidProposalOperationException(
                    "Only an expired draft can be marked as expired."
            );
        }

        transitionTo(ProposalStatus.EXPIRED, now);
    }

    public void withdraw(Instant now) {
        transitionTo(ProposalStatus.WITHDRAWN, now);
    }

    // Centralizes lifecycle invariant checks within the aggregate.
    private void requireStatus(ProposalStatus expectedStatus) {
        if (status != expectedStatus) {
            throw new InvalidProposalOperationException(
                    "Operation requires proposal status " + expectedStatus);
        }
    }

    private void validateOperationTime(Instant now) {
        Objects.requireNonNull(now, "Operation time is required");

        if (now.isBefore(updatedAt)) {
            throw new IllegalArgumentException(
                    "Operation time cannot precede the last update");
        }
    }

    public static Proposal createDraft(
            ProposalId id,
            ProposalDetails details,
            Instant createdAt
    ) {
        Proposal proposal = new Proposal(id, details.applicantDetails(), createdAt);
        proposal.details = details;

        return proposal;
    }

    public static Proposal restore(
            ProposalId id,
            ProposalDetails details,
            ProposalStatus status,
            Instant createdAt,
            Instant updatedAt
    ) {
        Proposal proposal = restore(
                id,
                details.applicantDetails(),
                status,
                createdAt,
                updatedAt
        );

        proposal.details = details;

        return proposal;
    }

    /**
     * Applies a permitted lifecycle transition while
     * protecting the aggregate's timestamp invariants.
     */
    private void transitionTo(
            ProposalStatus target,
            Instant now
    ) {

        validateOperationTime(now);

        if (!status.canTransitionTo(target)) {

            throw new InvalidProposalOperationException(
                    "Cannot transition proposal from "
                            + status
                            + " to "
                            + target
            );
        }

        this.status = target;
        this.updatedAt = now;
    }

    /**
     * Formally submits an editable proposal for validation.
     */
    public void submit(Instant now) {

        validateOperationTime(now);

        if (status == ProposalStatus.DRAFT && isDraftExpired(now)) {

            throw new InvalidProposalOperationException(
                    "An expired draft cannot be submitted."
            );
        }

        transitionTo(ProposalStatus.SUBMITTED, now);
    }

    /**
     * Records successful business validation.
     */
    public void recordValidationPassed(Instant now) {
        transitionTo(ProposalStatus.VALIDATED, now);
    }

    /**
     * Records failed business validation.
     */
    public void recordValidationFailed(Instant now) {
        transitionTo(ProposalStatus.INVALID, now);
    }

    /**
     * Reopens an invalid proposal for correction.
     */
    public void reopenForCorrection(Instant now) {
        transitionTo(ProposalStatus.DRAFT, now);
    }

    /**
     * Starts an initial underwriting assessment or
     * retries a pending assessment.
     */
    public void startUnderwriting(Instant now) {
        transitionTo(
                ProposalStatus.UNDER_UNDERWRITING,
                now
        );
    }

    /**
     * Records acceptance without additional terms.
     */
    public void recordAcceptance(Instant now) {
        transitionTo(ProposalStatus.ACCEPTED, now);
    }

    /**
     * Records acceptance with loading and/or exclusions.
     */
    public void recordAcceptanceWithTerms(Instant now) {
        transitionTo(
                ProposalStatus.ACCEPTED_WITH_TERMS,
                now
        );
    }

    /**
     * Records referral to a specialist underwriter.
     */
    public void recordReferral(Instant now) {
        transitionTo(
                ProposalStatus.REFERRED_TO_UNDERWRITER,
                now
        );
    }

    /**
     * Records an unavailable or unusable AI assessment.
     */
    public void markUnderwritingPending(Instant now) {
        transitionTo(ProposalStatus.PENDING, now);
    }

    /**
     * Records the applicant's acceptance of an offer.
     */
    public void recordOfferAccepted(Instant now) {
        transitionTo(ProposalStatus.OFFER_ACCEPTED, now);
    }

    /**
     * Records the applicant's rejection of an offer.
     */
    public void recordOfferRejected(Instant now) {
        transitionTo(ProposalStatus.OFFER_REJECTED, now);
    }

    /**
     * Records successful policy issuance.
     */
    public void recordPolicyIssued(Instant now) {
        transitionTo(ProposalStatus.POLICY_ISSUED, now);
    }

    public ProposalId getId() {
        return id;
    }

    public ApplicantDetails getApplicantDetails() {
        return details.applicantDetails();
    }

    public ProposalDetails getDetails() {
        return details;
    }

    public ProposalStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
