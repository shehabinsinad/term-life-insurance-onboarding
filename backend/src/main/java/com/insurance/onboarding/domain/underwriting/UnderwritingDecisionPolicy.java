package com.insurance.onboarding.domain.underwriting;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * Converts a usable AI risk estimation into a
 * deterministic insurance underwriting assessment.
 *
 * The AI model does not decide acceptance,
 * premium loading or coverage exclusions.
 */
public final class UnderwritingDecisionPolicy {

    public UnderwritingAssessment assess(
            RiskEstimation estimation,
            Set<CoverageExclusion> exclusions,
            Instant assessedAt
    ) {

        Objects.requireNonNull(
                estimation,
                "Risk estimation is required"
        );

        Objects.requireNonNull(
                assessedAt,
                "Assessment timestamp is required"
        );

        Set<CoverageExclusion> applicableExclusions =
                Set.copyOf(
                        Objects.requireNonNull(
                                exclusions,
                                "Coverage exclusions are required"
                        )
                );

        RiskScore score = estimation.score();
        RiskBand band = UnderwritingRiskRules.classify(score);

        /*
         * High-risk proposals must be referred.
         * No automatically offered terms are generated.
         */
        if (UnderwritingRiskRules.requiresReferral(band)) {

            return UnderwritingAssessment.aiAssessment(
                    score,
                    band,
                    UnderwritingDecision.REFER_TO_UNDERWRITER,
                    PremiumLoading.NONE,
                    Set.of(),
                    estimation.keyFactors(),
                    estimation.modelVersion(),
                    UnderwritingRiskRules.POLICY_VERSION,
                    assessedAt
            );
        }

        PremiumLoading loading = UnderwritingRiskRules.loadingFor(score);

        boolean requiresTerms = loading.isApplied()
                || !applicableExclusions.isEmpty();

        UnderwritingDecision decision = requiresTerms
                ? UnderwritingDecision.ACCEPT_WITH_TERMS
                : UnderwritingDecision.ACCEPT;

        return UnderwritingAssessment.aiAssessment(
                score,
                band,
                decision,
                loading,
                applicableExclusions,
                estimation.keyFactors(),
                estimation.modelVersion(),
                UnderwritingRiskRules.POLICY_VERSION,
                assessedAt
        );
    }
}