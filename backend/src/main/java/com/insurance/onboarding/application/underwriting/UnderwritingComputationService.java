package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.application.shared.OperationTime;
import com.insurance.onboarding.domain.underwriting.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Computes an underwriting assessment for an already
 * started attempt.
 *
 * Does not modify aggregates, persist information,
 * generate insurance offers or manage retries.
 *
 * The caller must invoke this service outside a
 * database transaction.
 */
public final class UnderwritingComputationService {

    private static final Logger log = LoggerFactory.getLogger(UnderwritingComputationService.class);
    private final MandatoryMedicalReferralPolicy mandatoryReferralPolicy;
    private final MlRiskFeatureMapper featureMapper;
    private final RiskEstimationGateway riskEstimationGateway;
    private final MlPredictionValidator predictionValidator;
    private final CoverageExclusionPolicy exclusionPolicy;
    private final UnderwritingDecisionPolicy decisionPolicy;
    private final Clock clock;

    public UnderwritingComputationService(
            MandatoryMedicalReferralPolicy mandatoryReferralPolicy,
            MlRiskFeatureMapper featureMapper,
            RiskEstimationGateway riskEstimationGateway,
            MlPredictionValidator predictionValidator,
            CoverageExclusionPolicy exclusionPolicy,
            UnderwritingDecisionPolicy decisionPolicy,
            Clock clock
    ) {
        this.mandatoryReferralPolicy = Objects.requireNonNull(mandatoryReferralPolicy);
        this.featureMapper = Objects.requireNonNull(featureMapper);
        this.riskEstimationGateway = Objects.requireNonNull(riskEstimationGateway);
        this.predictionValidator = Objects.requireNonNull(predictionValidator);
        this.exclusionPolicy = Objects.requireNonNull(exclusionPolicy);
        this.decisionPolicy = Objects.requireNonNull(decisionPolicy);
        this.clock = Objects.requireNonNull(clock);
    }

    public UnderwritingComputationResult compute(UnderwritingAttemptContext context) {

        Objects.requireNonNull(
                context,
                "Underwriting attempt context is required"
        );

        var details = context.proposalDetails();

        /*
         * Mandatory medical rules take priority over
         * automated ML-based underwriting.
         */
        Optional<UnderwritingAssessment> mandatoryReferral =
                mandatoryReferralPolicy.evaluate(
                        details.seriousMedicalDeclaration(),
                        assessmentTime(context)
                );

        if (mandatoryReferral.isPresent()) {

            log.info("Mandatory referral rule applies. AI prediction skipped.");
            return UnderwritingComputationResult.ruleBased(
                    context,
                    mandatoryReferral.get()
            );
        }

        /*
         * Map only the approved features using the
         * original submission assessment date.
         */
        MlRiskFeatures features =
                featureMapper.map(
                        details,
                        context.assessmentDate()
                );
        log.debug("Mandatory referral rule did not apply. Approved ML features prepared.");

        /*
         * Technical failures propagate to the orchestration
         * layer. Never substitute a default risk score.
         */
        log.info("Requesting a risk prediction from FastAPI.");
        MlRiskPrediction prediction =
                riskEstimationGateway.estimate(features);

        ValidatedMlPrediction validatedPrediction =
                predictionValidator.validate(prediction);

        Set<CoverageExclusion> exclusions =
                exclusionPolicy.evaluate(
                        details.healthDeclaration(),
                        details.lifestyleDeclaration()
                );

        /*
         * Java owns the final underwriting policy.
         */
        UnderwritingAssessment assessment =
                decisionPolicy.assess(
                        validatedPrediction.riskEstimation(),
                        exclusions,
                        assessmentTime(context)
                );

        log.debug("ML response verified (model {}, schema {}, explanation {}).",
                prediction.modelVersion(), prediction.featureSchemaVersion(), prediction.explanationMethod());
        log.debug("AI score {}; normalized score {}; risk band {}; Java decision {}; loading {}%; {} exclusion(s).",
                prediction.riskScore(), assessment.riskScore().value(), assessment.riskBand(),
                assessment.decision(), assessment.loading().percentage(), assessment.exclusions().size());
        return UnderwritingComputationResult.aiBased(
                context,
                assessment,
                validatedPrediction
        );
    }

    private Instant assessmentTime(UnderwritingAttemptContext context) {
        return OperationTime.nowAtLeast(
                clock,
                context.attemptStartedAt()
        );
    }
}
