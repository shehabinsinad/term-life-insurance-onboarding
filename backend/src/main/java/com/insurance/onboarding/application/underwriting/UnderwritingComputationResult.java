package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.proposal.ProposalId;
import com.insurance.onboarding.domain.underwriting.AssessmentSource;
import com.insurance.onboarding.domain.underwriting.UnderwritingAssessment;

import java.util.Objects;
import java.util.Optional;

/**
 * Successful underwriting computation awaiting
 * transactional finalization.
 *
 * AI assessments retain their validated prediction
 * evidence. Rule-based referrals have no AI evidence.
 */
public record UnderwritingComputationResult(
        ProposalId proposalId,
        int attemptNumber,
        UnderwritingAssessment assessment,
        ValidatedMlPrediction validatedPrediction
) {

    public UnderwritingComputationResult {

        Objects.requireNonNull(
                proposalId,
                "Proposal ID is required"
        );

        if (attemptNumber <= 0) {
            throw new IllegalArgumentException(
                    "Underwriting attempt number must be positive"
            );
        }

        Objects.requireNonNull(
                assessment,
                "Underwriting assessment is required"
        );

        if (assessment.source() == AssessmentSource.RULE
                && validatedPrediction != null) {

            throw new IllegalArgumentException(
                    "Rule-based assessments cannot contain ML evidence"
            );
        }

        if (assessment.source() == AssessmentSource.AI) {

            Objects.requireNonNull(
                    validatedPrediction,
                    "AI assessments require validated ML evidence"
            );

            if (!Objects.equals(
                    assessment.riskScore(),
                    validatedPrediction.riskEstimation().score()
            )) {
                throw new IllegalArgumentException(
                        "Assessment score must match validated prediction"
                );
            }

            if (!Objects.equals(
                    assessment.modelVersion(),
                    validatedPrediction.riskEstimation().modelVersion()
            )) {
                throw new IllegalArgumentException(
                        "Assessment model version must match validated prediction"
                );
            }

            if (!assessment.keyFactors().equals(
                    validatedPrediction.riskEstimation().keyFactors()
            )) {
                throw new IllegalArgumentException(
                        "Assessment factors must match validated prediction"
                );
            }
        }
    }

    public static UnderwritingComputationResult ruleBased(
            UnderwritingAttemptContext context,
            UnderwritingAssessment assessment
    ) {

        if (assessment.source() != AssessmentSource.RULE) {
            throw new IllegalArgumentException("Expected a rule-based assessment");
        }

        return new UnderwritingComputationResult(
                context.proposalId(),
                context.attemptNumber(),
                assessment,
                null
        );
    }

    public static UnderwritingComputationResult aiBased(
            UnderwritingAttemptContext context,
            UnderwritingAssessment assessment,
            ValidatedMlPrediction prediction
    ) {

        if (assessment.source() != AssessmentSource.AI) {
            throw new IllegalArgumentException("Expected an AI-based assessment");
        }

        return new UnderwritingComputationResult(
                context.proposalId(),
                context.attemptNumber(),
                assessment,
                prediction
        );
    }

    public Optional<ValidatedMlPrediction> predictionEvidence() {
        return Optional.ofNullable(validatedPrediction);
    }

    @Override
    public String toString() {
        return "UnderwritingComputationResult[redacted]";
    }
}