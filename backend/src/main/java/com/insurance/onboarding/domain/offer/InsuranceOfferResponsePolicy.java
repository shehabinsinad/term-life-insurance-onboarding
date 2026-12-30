package com.insurance.onboarding.domain.offer;

import com.insurance.onboarding.domain.proposal.Proposal;
import com.insurance.onboarding.domain.proposal.ProposalStatus;

import java.util.Objects;

/**
 * Protects the consistency of applicant offer responses.
 *
 * Individual aggregate transitions remain enforced
 * by the respective aggregates.
 */
public final class InsuranceOfferResponsePolicy {

    private InsuranceOfferResponsePolicy() {}

    public static boolean canRespondTo(ProposalStatus status) {
        return status == ProposalStatus.ACCEPTED
                || status == ProposalStatus.ACCEPTED_WITH_TERMS;
    }

    public static void validateOpenOffer(
            Proposal proposal,
            InsuranceOffer offer
    ) {

        Objects.requireNonNull(proposal);
        Objects.requireNonNull(offer);

        if (!canRespondTo(proposal.getStatus())) {
            throw new InvalidInsuranceOfferOperationException(
                    "This application is not eligible "
                            + "for an insurance offer response."
            );
        }

        if (!proposal.getId().equals(offer.proposalId())) {
            throw new IllegalStateException(
                    "Proposal and insurance offer do not match"
            );
        }

        if (!offer.isOpen()) {
            throw new IllegalStateException(
                    "Accepted proposal does not have an open offer"
            );
        }

        boolean conditionalAcceptance = proposal.getStatus()
                        == ProposalStatus.ACCEPTED_WITH_TERMS;

        if (offer.terms().hasSpecialTerms() != conditionalAcceptance) {
            throw new IllegalStateException(
                    "Proposal status and offer terms "
                            + "are inconsistent"
            );
        }
    }
}