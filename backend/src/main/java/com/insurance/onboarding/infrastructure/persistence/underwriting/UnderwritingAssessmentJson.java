package com.insurance.onboarding.infrastructure.persistence.underwriting;

import com.insurance.onboarding.domain.underwriting.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

/**
 * Explicit JSON persistence representation of a
 * completed underwriting assessment.
 *
 * Derived properties and domain behaviour are excluded.
 */
public record UnderwritingAssessmentJson(

        AssessmentSource source,
        RiskScore riskScore,
        RiskBand riskBand,
        UnderwritingDecision decision,
        LoadingJson loading,
        Set<CoverageExclusion> exclusions,
        Set<MedicalReferralReason> referralReasons,
        List<RiskFactor> keyFactors,
        String modelVersion,
        String policyVersion,
        Instant assessedAt

) {

    public static UnderwritingAssessmentJson fromDomain(
            UnderwritingAssessment assessment
    ) {

        return new UnderwritingAssessmentJson(
                assessment.source(),
                assessment.riskScore(),
                assessment.riskBand(),
                assessment.decision(),

                new LoadingJson(assessment.loading().percentage()),

                assessment.exclusions(),
                assessment.referralReasons(),
                assessment.keyFactors(),
                assessment.modelVersion(),
                assessment.policyVersion(),
                assessment.assessedAt().truncatedTo(ChronoUnit.MICROS)
        );
    }

    public UnderwritingAssessment toDomain() {

        return new UnderwritingAssessment(
                source,
                riskScore,
                riskBand,
                decision,

                new PremiumLoading(loading.percentage()),

                exclusions,
                referralReasons,
                keyFactors,
                modelVersion,
                policyVersion,
                assessedAt
        );
    }

    /**
     * Stores only the actual loading percentage,
     * excluding derived properties such as isApplied().
     */
    public record LoadingJson(int percentage) { }
}