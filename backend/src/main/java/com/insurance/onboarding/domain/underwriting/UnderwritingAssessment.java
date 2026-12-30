package com.insurance.onboarding.domain.underwriting;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable result of a completed underwriting assessment.
 *
 * Technical failures are represented separately and must
 * never be converted into a fabricated insurance decision.
 */
public record UnderwritingAssessment(

        AssessmentSource source,
        RiskScore riskScore,
        RiskBand riskBand,
        UnderwritingDecision decision,
        PremiumLoading loading,
        Set<CoverageExclusion> exclusions,
        Set<MedicalReferralReason> referralReasons,
        List<RiskFactor> keyFactors,
        String modelVersion,
        String policyVersion,
        Instant assessedAt

) {

    public UnderwritingAssessment {

        Objects.requireNonNull(
                source,
                "Assessment source is required"
        );

        Objects.requireNonNull(
                decision,
                "Underwriting decision is required"
        );

        Objects.requireNonNull(
                loading,
                "Premium loading is required"
        );

        Objects.requireNonNull(
                assessedAt,
                "Assessment timestamp is required"
        );

        exclusions = Set.copyOf(
                Objects.requireNonNull(exclusions)
        );

        referralReasons = Set.copyOf(
                Objects.requireNonNull(referralReasons)
        );

        keyFactors = List.copyOf(
                Objects.requireNonNull(keyFactors)
        );

        if (policyVersion == null || policyVersion.isBlank()) {

            throw new IllegalArgumentException(
                    "Underwriting policy version is required."
            );
        }

        validateAssessmentSource(
                source,
                riskScore,
                riskBand,
                decision,
                referralReasons,
                keyFactors,
                modelVersion
        );

        validateDecisionTerms(
                decision,
                loading,
                exclusions
        );

        validateRiskConsistency(
                source,
                riskScore,
                riskBand,
                loading
        );
    }

    /**
     * Creates a mandatory rule-based referral without
     * invoking or inventing an AI assessment.
     */
    public static UnderwritingAssessment ruleReferral(
            Set<MedicalReferralReason> reasons,
            String policyVersion,
            Instant assessedAt
    ) {

        return new UnderwritingAssessment(
                AssessmentSource.RULE,
                null,
                null,
                UnderwritingDecision.REFER_TO_UNDERWRITER,
                PremiumLoading.NONE,
                Set.of(),
                reasons,
                List.of(),
                null,
                policyVersion,
                assessedAt
        );
    }

    /**
     * Creates an assessment based on AI risk estimation
     * and the Java underwriting decision policy.
     */
    public static UnderwritingAssessment aiAssessment(
            RiskScore score,
            RiskBand band,
            UnderwritingDecision decision,
            PremiumLoading loading,
            Set<CoverageExclusion> exclusions,
            List<RiskFactor> keyFactors,
            String modelVersion,
            String policyVersion,
            Instant assessedAt
    ) {

        return new UnderwritingAssessment(
                AssessmentSource.AI,
                score,
                band,
                decision,
                loading,
                exclusions,
                Set.of(),
                keyFactors,
                modelVersion,
                policyVersion,
                assessedAt
        );
    }

    public boolean isOfferEligible() {

        return decision == UnderwritingDecision.ACCEPT || decision
                == UnderwritingDecision.ACCEPT_WITH_TERMS;
    }

    private static void validateAssessmentSource(
            AssessmentSource source,
            RiskScore riskScore,
            RiskBand riskBand,
            UnderwritingDecision decision,
            Set<MedicalReferralReason> referralReasons,
            List<RiskFactor> keyFactors,
            String modelVersion
    ) {

        if (source == AssessmentSource.RULE) {

            if (decision != UnderwritingDecision.REFER_TO_UNDERWRITER) {

                throw new IllegalArgumentException(
                        "Rule-based assessments must be referrals."
                );
            }

            if (riskScore != null
                    || riskBand != null
                    || modelVersion != null
                    || !keyFactors.isEmpty()) {

                throw new IllegalArgumentException(
                        "Rule-based referrals must not contain AI results."
                );
            }

            if (referralReasons.isEmpty()) {

                throw new IllegalArgumentException(
                        "At least one medical referral reason is required."
                );
            }

        } else {

            if (riskScore == null || riskBand == null) {

                throw new IllegalArgumentException(
                        "AI assessments require a risk score and band."
                );
            }

            if (modelVersion == null
                    || modelVersion.isBlank()) {

                throw new IllegalArgumentException(
                        "AI assessments require a model version."
                );
            }

            if (keyFactors.isEmpty()) {

                throw new IllegalArgumentException(
                        "AI assessments require explanatory risk factors."
                );
            }

            if (!referralReasons.isEmpty()) {

                throw new IllegalArgumentException(
                        "Mandatory medical referrals must use RULE source."
                );
            }

            boolean highRisk = riskBand == RiskBand.HIGH
                    || riskBand == RiskBand.VERY_HIGH;

            boolean referred = decision
                    == UnderwritingDecision.REFER_TO_UNDERWRITER;

            if (highRisk != referred) {

                throw new IllegalArgumentException(
                        "Underwriting decision is inconsistent with risk band."
                );
            }
        }
    }

    private static void validateDecisionTerms(
            UnderwritingDecision decision,
            PremiumLoading loading,
            Set<CoverageExclusion> exclusions
    ) {

        boolean hasTerms = loading.isApplied()
                || !exclusions.isEmpty();

        switch (decision) {

            case ACCEPT -> {

                if (hasTerms) {
                    throw new IllegalArgumentException(
                            "Unconditional acceptance cannot contain terms."
                    );
                }
            }

            case ACCEPT_WITH_TERMS -> {

                if (!hasTerms) {
                    throw new IllegalArgumentException(
                            "Conditional acceptance requires loading or exclusions."
                    );
                }
            }

            case REFER_TO_UNDERWRITER -> {

                if (hasTerms) {
                    throw new IllegalArgumentException(
                            "Referral cannot contain automatically offered terms."
                    );
                }
            }
        }
    }

    /**
     * Ensures the stored AI assessment is consistent
     * with the current underwriting risk rules.
     */
    private static void validateRiskConsistency(
            AssessmentSource source,
            RiskScore riskScore,
            RiskBand riskBand,
            PremiumLoading loading
    ) {

        if (source != AssessmentSource.AI) {
            return;
        }

        RiskBand expectedBand = UnderwritingRiskRules.classify(riskScore);

        if (riskBand != expectedBand) {
            throw new IllegalArgumentException(
                    "Risk band is inconsistent with risk score."
            );
        }

        if (UnderwritingRiskRules.requiresReferral(expectedBand)) {
            // Existing decision-term validation already
            // prevents loading on referred applications.
            return;
        }

        PremiumLoading expectedLoading = UnderwritingRiskRules.loadingFor(riskScore);

        if (!expectedLoading.equals(loading)) {
            throw new IllegalArgumentException(
                    "Premium loading is inconsistent with risk score."
            );
        }
    }
}