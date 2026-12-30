package com.insurance.onboarding.application.view;

import com.insurance.onboarding.domain.offer.InsuranceOffer;
import com.insurance.onboarding.domain.offer.InsuranceOfferStatus;

import com.insurance.onboarding.domain.proposal.ProposalStatus;

import com.insurance.onboarding.domain.underwriting.AssessmentSource;
import com.insurance.onboarding.domain.underwriting.UnderwritingAssessment;
import com.insurance.onboarding.domain.underwriting.UnderwritingDecision;

import java.util.Objects;

/**
 * Constructs a privacy-safe applicant-facing
 * underwriting result from persisted domain state.
 *
 * This service does not perform underwriting,
 * calculate premiums or retrieve applicant credentials.
 */
public class ApplicantUnderwritingProjectionService {

    private final ApplicantRiskFactorMapper riskFactorMapper;
    private final ApplicantInsuranceOfferMapper offerMapper;

    public ApplicantUnderwritingProjectionService(
            ApplicantRiskFactorMapper riskFactorMapper,
            ApplicantInsuranceOfferMapper offerMapper
    ) {
        this.riskFactorMapper = Objects.requireNonNull(riskFactorMapper);
        this.offerMapper = Objects.requireNonNull(offerMapper);
    }

    public ApplicantUnderwritingView project(
            ProposalStatus status,
            UnderwritingAssessment assessment,
            InsuranceOffer offer
    ) {

        Objects.requireNonNull(status);

        return switch (status) {

            case VALIDATED -> ApplicantUnderwritingView.statusOnly(
                    ApplicantUnderwritingOutcome.AWAITING_ASSESSMENT,
                    "Your application has passed validation "
                            + "and is awaiting underwriting assessment."
                    );

            case UNDER_UNDERWRITING -> ApplicantUnderwritingView.statusOnly(
                    ApplicantUnderwritingOutcome.ASSESSMENT_IN_PROGRESS,
                    "Your application is being assessed."
                    );

            case ACCEPTED -> projectAccepted(
                    assessment,
                    offer,
                    false
            );

            case ACCEPTED_WITH_TERMS -> projectAccepted(
                    assessment,
                    offer,
                    true
                    );

            case REFERRED_TO_UNDERWRITER -> ApplicantUnderwritingView.statusOnly(
                    ApplicantUnderwritingOutcome.REFERRED_TO_UNDERWRITER,
                    "Your application requires "
                            + "further underwriting review."
                    );

            case PENDING -> ApplicantUnderwritingView.statusOnly(
                    ApplicantUnderwritingOutcome.PENDING,
                    "We could not complete your automated "
                            + "underwriting assessment. "
                            + "An insurance offer is not "
                            + "currently available."
                    );

            case OFFER_REJECTED -> null;

            default -> null;
        };
    }

    private ApplicantUnderwritingView projectAccepted(
            UnderwritingAssessment assessment,
            InsuranceOffer offer,
            boolean conditionalAcceptance
    ) {
        validateAcceptedState(
                assessment,
                offer,
                conditionalAcceptance
        );

        ApplicantUnderwritingOutcome outcome = conditionalAcceptance
                ? ApplicantUnderwritingOutcome.ACCEPTED_WITH_TERMS
                : ApplicantUnderwritingOutcome.ACCEPTED;

        String message = conditionalAcceptance
                ? "Your application has been accepted " + "with additional terms."
                : "Your application has been accepted " + "under standard terms.";

        return new ApplicantUnderwritingView(
                outcome,
                message,
                assessment.riskBand(),
                riskFactorMapper.map(assessment.keyFactors()),
                offerMapper.map(offer)
        );
    }

    private void validateAcceptedState(
            UnderwritingAssessment assessment,
            InsuranceOffer offer,
            boolean conditionalAcceptance
    ) {

        if (assessment == null || offer == null) {
            throw new IllegalStateException(
                    "Accepted proposal is missing "
                            + "underwriting assessment or offer"
            );
        }

        if (assessment.source() != AssessmentSource.AI) {
            throw new IllegalStateException(
                    "Accepted proposal has invalid assessment source"
            );
        }

        UnderwritingDecision expectedDecision = conditionalAcceptance
                ? UnderwritingDecision.ACCEPT_WITH_TERMS
                : UnderwritingDecision.ACCEPT;

        if (assessment.decision() != expectedDecision) {
            throw new IllegalStateException(
                    "Proposal status and underwriting decision "
                            + "are inconsistent"
            );
        }

        if (offer.status() != InsuranceOfferStatus.OPEN) {
            throw new IllegalStateException(
                    "Accepted proposal does not have an open offer"
            );
        }

        if (offer.terms().hasSpecialTerms() != conditionalAcceptance) {
            throw new IllegalStateException(
                    "Proposal status and offer terms "
                            + "are inconsistent"
            );
        }

        if (!assessment.loading().equals(offer.terms()
                        .premiumBreakdown()
                        .loading()
        )) {
            throw new IllegalStateException(
                    "Assessment and offer loading are inconsistent"
            );
        }

        if (!assessment.exclusions().equals(offer.terms().exclusions())) {
            throw new IllegalStateException(
                    "Assessment and offer exclusions "
                            + "are inconsistent"
            );
        }
    }
}