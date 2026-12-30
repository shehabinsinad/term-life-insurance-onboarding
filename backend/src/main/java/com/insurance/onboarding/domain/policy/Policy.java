package com.insurance.onboarding.domain.policy;

import com.insurance.onboarding.domain.offer.InsuranceOffer;
import com.insurance.onboarding.domain.offer.InsuranceOfferId;
import com.insurance.onboarding.domain.offer.InsuranceOfferStatus;

import com.insurance.onboarding.domain.proposal.Proposal;
import com.insurance.onboarding.domain.proposal.ProposalId;
import com.insurance.onboarding.domain.proposal.ProposalStatus;

import java.time.Instant;
import java.util.Objects;

/**
 * Aggregate root representing an issued
 * term life insurance policy.
 *
 * The policy preserves the agreed commercial terms
 * and policyholder snapshot at issuance.
 *
 * Post-issuance policy administration is outside
 * the current prototype scope.
 */
public final class Policy {

    private final PolicyId id;
    private final PolicyNumber policyNumber;
    private final ProposalId proposalId;
    private final InsuranceOfferId offerId;
    private final PolicyholderDetails policyholderDetails;
    private final PolicyTerms terms;
    private final PolicyPeriod period;
    private final Instant issuedAt;

    private Policy(
            PolicyId id,
            PolicyNumber policyNumber,
            ProposalId proposalId,
            InsuranceOfferId offerId,
            PolicyholderDetails policyholderDetails,
            PolicyTerms terms,
            PolicyPeriod period,
            Instant issuedAt
    ) {

        this.id = Objects.requireNonNull(id);
        this.policyNumber = Objects.requireNonNull(policyNumber);
        this.proposalId = Objects.requireNonNull(proposalId);
        this.offerId = Objects.requireNonNull(offerId);
        this.policyholderDetails = Objects.requireNonNull(policyholderDetails);
        this.terms = Objects.requireNonNull(terms);
        this.period = Objects.requireNonNull(period);
        this.issuedAt = Objects.requireNonNull(issuedAt);

        validateInvariants();
    }

    /**
     * Issues a policy from an accepted proposal
     * and its associated accepted insurance offer.
     *
     * Both aggregate transitions must already have
     * occurred within the issuance transaction.
     */
    public static Policy issue(
            PolicyId id,
            PolicyNumber policyNumber,
            Proposal proposal,
            InsuranceOffer offer,
            Instant issuedAt
    ) {

        Objects.requireNonNull(proposal);
        Objects.requireNonNull(offer);
        Objects.requireNonNull(issuedAt);

        if (proposal.getStatus() != ProposalStatus.OFFER_ACCEPTED) {
            throw new IllegalStateException(
                    "Policy issuance requires an accepted offer"
            );
        }

        if (offer.status() != InsuranceOfferStatus.ACCEPTED) {
            throw new IllegalStateException(
                    "Insurance offer has not been accepted"
            );
        }

        if (!proposal.getId().equals(offer.proposalId())) {
            throw new IllegalStateException(
                    "Proposal and insurance offer do not match"
            );
        }

        if (offer.respondedAt() == null) {
            throw new IllegalStateException(
                    "Accepted offer is missing its response timestamp"
            );
        }

        if (issuedAt.isBefore(offer.respondedAt())
                || issuedAt.isBefore(offer.updatedAt())
                || issuedAt.isBefore(proposal.getUpdatedAt())
        ) {
            throw new IllegalArgumentException(
                    "Policy issuance cannot precede offer acceptance"
            );
        }

        PolicyholderDetails policyholder =
                PolicyholderDetails.from(proposal.getApplicantDetails());

        PolicyTerms terms = PolicyTerms.from(offer.terms());

        PolicyPeriod period =
                PolicyPeriod.fromIssuance(
                        issuedAt,
                        terms.pricingInput().policyTerm()
                );

        return new Policy(
                id,
                policyNumber,
                proposal.getId(),
                offer.id(),
                policyholder,
                terms,
                period,
                issuedAt
        );
    }

    /**
     * Restores previously issued policy state.
     *
     * Does not repeat the original issuance operation.
     */
    public static Policy reconstitute(
            PolicyId id,
            PolicyNumber policyNumber,
            ProposalId proposalId,
            InsuranceOfferId offerId,
            PolicyholderDetails policyholderDetails,
            PolicyTerms terms,
            PolicyPeriod period,
            Instant issuedAt
    ) {
        return new Policy(
                id,
                policyNumber,
                proposalId,
                offerId,
                policyholderDetails,
                terms,
                period,
                issuedAt
        );
    }

    private void validateInvariants() {

        if (period.policyTerm() != terms.pricingInput().policyTerm()) {
            throw new IllegalArgumentException(
                    "Policy period and accepted term are inconsistent"
            );
        }

        PolicyPeriod expectedPeriod = PolicyPeriod.fromIssuance(
                        issuedAt,
                        terms.pricingInput().policyTerm()
                );

        if (!expectedPeriod.equals(period)) {
            throw new IllegalArgumentException(
                    "Policy period is inconsistent with issuance time"
            );
        }

        if (policyNumber.issuanceYear() != period.commencementDate().getYear()) {
            throw new IllegalArgumentException(
                    "Policy number year is inconsistent with issuance"
            );
        }

        if (!policyholderDetails.dateOfBirth().isBefore(period.commencementDate())) {
            throw new IllegalArgumentException(
                    "Policyholder date of birth must precede commencement"
            );
        }
    }

    public PolicyId id() {
        return id;
    }

    public PolicyNumber policyNumber() {
        return policyNumber;
    }

    public ProposalId proposalId() {
        return proposalId;
    }

    public InsuranceOfferId offerId() {
        return offerId;
    }

    public PolicyholderDetails policyholderDetails() {
        return policyholderDetails;
    }

    public PolicyTerms terms() {
        return terms;
    }

    public PolicyPeriod period() {
        return period;
    }

    public Instant issuedAt() {
        return issuedAt;
    }

    @Override
    public String toString() {
        return "Policy[issuedAt=" + issuedAt + "]";
    }
}