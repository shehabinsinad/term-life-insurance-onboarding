package com.insurance.onboarding.domain.underwriting;

import static org.assertj.core.api.Assertions.assertThat;
import com.insurance.onboarding.domain.proposal.risk.MedicalConditionCategory;
import com.insurance.onboarding.domain.proposal.LifestyleDeclaration;
import com.insurance.onboarding.domain.proposal.HealthDeclaration;
import com.insurance.onboarding.domain.proposal.risk.SeriousMedicalDeclaration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UnderwritingDecisionTest {
    private static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");

    private static final String MODEL_VERSION = "rf-v1";

    private static final List<RiskFactor> FACTORS = List.of(
                    new RiskFactor("smoker", new BigDecimal("12.4"))
            );

    private final UnderwritingDecisionPolicy policy = new UnderwritingDecisionPolicy();

    @ParameterizedTest(name = "[{index}] {argumentsWithNames}")
    @CsvSource({
            "30, LOW, ACCEPT, 0",
            "31, MEDIUM, ACCEPT_WITH_TERMS, 25",
            "41, MEDIUM, ACCEPT_WITH_TERMS, 50",
            "51, MEDIUM, ACCEPT_WITH_TERMS, 75",
            "60, MEDIUM, ACCEPT_WITH_TERMS, 75",
            "61, HIGH, REFER_TO_UNDERWRITER, 0"
    })
    void shouldApplyUnderwritingPolicy(
            int score,
            RiskBand expectedBand,
            UnderwritingDecision expectedDecision,
            int expectedLoading
    ) {
        UnderwritingAssessment assessment = policy.assess(
                        estimation(score),
                        Set.of(),
                        NOW
                );

        assertEquals(new RiskScore(score), assessment.riskScore());

        assertEquals(expectedBand, assessment.riskBand());

        assertEquals(expectedDecision, assessment.decision());

        assertEquals(expectedLoading, assessment.loading().percentage());

        assertEquals(
                expectedDecision
                        != UnderwritingDecision.REFER_TO_UNDERWRITER,
                assessment.isOfferEligible()
        );

        assertTrue(assessment.exclusions().isEmpty());
    }

    @Test
    void shouldAcceptLowRiskWithExclusionsAsConditional() {
        Set<CoverageExclusion> exclusions = Set.of(CoverageExclusion.HAZARDOUS_ACTIVITIES);

        var assessment = policy.assess(estimation(20), exclusions, NOW);

        assertEquals(RiskBand.LOW, assessment.riskBand());

        assertEquals(UnderwritingDecision.ACCEPT_WITH_TERMS, assessment.decision());

        assertEquals(PremiumLoading.NONE, assessment.loading());

        assertEquals(exclusions, assessment.exclusions());

        assertTrue(assessment.isOfferEligible());
    }

    private RiskEstimation estimation(int score) {
        return new RiskEstimation(new RiskScore(score), FACTORS, MODEL_VERSION);
    }

    private static final Instant REFERRAL_TIME = Instant.parse("2026-11-30T10:00:00Z");

    private final MandatoryMedicalReferralPolicy medicalPolicy = new MandatoryMedicalReferralPolicy();

    @Test
    void shouldReferForRecentCancer() {
        var declaration = new SeriousMedicalDeclaration(false, true, false, false, false);
        var assessment = medicalPolicy.evaluate(declaration, REFERRAL_TIME).orElseThrow();

        assertEquals(AssessmentSource.RULE, assessment.source());
        assertEquals(UnderwritingDecision.REFER_TO_UNDERWRITER, assessment.decision());
        assertEquals(Set.of(MedicalReferralReason.RECENT_CANCER), assessment.referralReasons());
        assertFalse(assessment.isOfferEligible());
    }

    private final CoverageExclusionPolicy exclusionPolicy = new CoverageExclusionPolicy();

    @Test
    void shouldApplyOnlyTheDeclaredLifestyleExclusions() {
        Set<CoverageExclusion> exclusions = exclusionPolicy.evaluate(
                medicalDeclaration(Set.of(MedicalConditionCategory.DIABETES)),
                lifestyle(true, true)
        );

        assertThat(exclusions).containsExactlyInAnyOrder(
                CoverageExclusion.HAZARDOUS_ACTIVITIES,
                CoverageExclusion.HIGH_RISK_TRAVEL
        );
    }

    private HealthDeclaration medicalDeclaration(Set<MedicalConditionCategory> categories) {
        return new HealthDeclaration(
                new BigDecimal("170"),
                new BigDecimal("70"),

                false,
                false,

                !categories.isEmpty(),
                categories,
                categories.isEmpty()
                        ? null
                        : "Synthetic medical declaration",

                false,
                Set.of(),
                null,

                false,
                null
        );
    }

    private LifestyleDeclaration lifestyle(boolean hazardousActivities, boolean highRiskTravel) {
        return new LifestyleDeclaration(
                hazardousActivities,

                hazardousActivities
                        ? "Synthetic hazardous activity"
                        : null,

                highRiskTravel,

                highRiskTravel
                        ? "Synthetic travel declaration"
                        : null,

                BigDecimal.ZERO
        );
    }

}
