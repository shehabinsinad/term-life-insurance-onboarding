package com.insurance.onboarding.domain.proposal;

public enum ProposalStatus {

    DRAFT,
    SUBMITTED,
    INVALID,
    VALIDATED,
    UNDER_UNDERWRITING,
    PENDING,
    ACCEPTED,
    ACCEPTED_WITH_TERMS,
    REFERRED_TO_UNDERWRITER,
    OFFER_ACCEPTED,
    OFFER_REJECTED,
    POLICY_ISSUED,
    WITHDRAWN,
    EXPIRED;

    /**
     * Defines the permitted lifecycle transitions
     * for a term life proposal.
     */
    public boolean canTransitionTo(ProposalStatus target) {

        if (target == null) {
            return false;
        }

        return switch (this) {

            case DRAFT -> target == SUBMITTED
                    || target == WITHDRAWN
                    || target == EXPIRED;

            case SUBMITTED -> target == VALIDATED
                    || target == INVALID;

            case INVALID -> target == DRAFT
                    || target == WITHDRAWN;

            case VALIDATED -> target == UNDER_UNDERWRITING
                    || target == WITHDRAWN;

            case UNDER_UNDERWRITING -> target == ACCEPTED
                    || target == ACCEPTED_WITH_TERMS
                    || target == REFERRED_TO_UNDERWRITER
                    || target == PENDING
                    || target == WITHDRAWN;

            case PENDING -> target == UNDER_UNDERWRITING
                    || target == WITHDRAWN;

            case ACCEPTED, ACCEPTED_WITH_TERMS -> target == OFFER_ACCEPTED
                    || target == OFFER_REJECTED
                    || target == WITHDRAWN;

            case REFERRED_TO_UNDERWRITER -> target == WITHDRAWN;

            case OFFER_ACCEPTED -> target == POLICY_ISSUED;

            case POLICY_ISSUED,
                 OFFER_REJECTED,
                 WITHDRAWN,
                 EXPIRED -> false;
        };
    }

    public boolean isTerminal() {
        return switch (this) {
            case POLICY_ISSUED,
                 OFFER_REJECTED,
                 WITHDRAWN,
                 EXPIRED -> true;

            default -> false;
        };
    }
}