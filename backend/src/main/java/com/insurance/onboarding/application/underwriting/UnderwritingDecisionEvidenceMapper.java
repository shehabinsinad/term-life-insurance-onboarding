package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.offer.InsuranceOffer;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Constructs internal decision-history evidence
 * without serializing mutable aggregate roots.
 *
 * These maps must not be exposed directly through
 * applicant-facing API responses.
 */
public final class UnderwritingDecisionEvidenceMapper {

    public Map<String, Object> assessmentEvidence(
            UnderwritingAttemptContext context,
            UnderwritingComputationResult computation
    ) {

        var assessment = computation.assessment();

        Map<String, Object> evidence = new LinkedHashMap<>();

        evidence.put("attemptNumber", context.attemptNumber());
        evidence.put("assessmentDate", context.assessmentDate().toString());
        evidence.put("assessedAt", assessment.assessedAt().toString());
        evidence.put("source", assessment.source().name());
        evidence.put("decision", assessment.decision().name());
        evidence.put("policyVersion", assessment.policyVersion());
        evidence.put("loadingPercentage", assessment.loading().percentage());

        evidence.put(
                "exclusions",
                assessment.exclusions()
                        .stream()
                        .map(Enum::name)
                        .sorted()
                        .toList()
        );

        evidence.put(
                "referralReasons",
                assessment.referralReasons()
                        .stream()
                        .map(Enum::name)
                        .sorted()
                        .toList()
        );

        computation.predictionEvidence()
                .ifPresent(validated -> {

                    MlRiskPrediction prediction =
                            validated.prediction();

                    evidence.put(
                            "normalizedRiskScore",
                            assessment.riskScore().value()
                    );

                    evidence.put(
                            "riskBand",
                            assessment.riskBand().name()
                    );

                    evidence.put(
                            "modelVersion",
                            prediction.modelVersion()
                    );

                    evidence.put(
                            "featureSchemaVersion",
                            prediction.featureSchemaVersion()
                    );

                    evidence.put(
                            "rawPrediction",
                            prediction.rawPrediction()
                    );

                    evidence.put(
                            "returnedRiskScore",
                            prediction.riskScore()
                    );

                    evidence.put(
                            "explanationMethod",
                            prediction.explanationMethod()
                    );

                    evidence.put(
                            "keyFactors",
                            prediction.keyFactors()
                                    .stream()
                                    .map(factor -> Map.of(
                                            "feature",
                                            factor.feature(),
                                            "contribution",
                                            factor.contribution()
                                    ))
                                    .toList()
                    );

                    if (prediction.baseValue() != null) {

                        evidence.put(
                                "baseValue",
                                prediction.baseValue()
                        );
                    }

                    if (prediction.otherFactorsContribution()
                            != null) {

                        evidence.put(
                                "otherFactorsContribution",
                                prediction.otherFactorsContribution()
                        );
                    }
                });

        return Map.copyOf(evidence);
    }

    public Map<String, Object> offerEvidence(InsuranceOffer offer) {

        Objects.requireNonNull(offer);

        var terms = offer.terms();
        var premium = terms.premiumBreakdown();
        var schedule = premium.paymentSchedule();

        return Map.ofEntries(

                Map.entry(
                        "offerId",
                        offer.id().value().toString()
                ),

                Map.entry(
                        "offerStatus",
                        offer.status().name()
                ),

                Map.entry(
                        "annualPremium",
                        premium.annualPremium().amount()
                ),

                Map.entry(
                        "standardAnnualPremium",
                        premium.standardAnnualPremium().amount()
                ),

                Map.entry(
                        "loadingPercentage",
                        premium.loading().percentage()
                ),

                Map.entry(
                        "loadingAmount",
                        premium.loadingAmount().amount()
                ),

                Map.entry(
                        "paymentFrequency",
                        schedule.frequency().name()
                ),

                Map.entry(
                        "regularInstallment",
                        schedule.regularInstallment().amount()
                ),

                Map.entry(
                        "finalInstallment",
                        schedule.finalInstallment().amount()
                ),

                Map.entry(
                        "exclusions",
                        terms.exclusions()
                                .stream()
                                .map(Enum::name)
                                .sorted()
                                .toList()
                ),

                Map.entry(
                        "pricingVersion",
                        premium.pricingVersion()
                ),

                Map.entry(
                        "underwritingPolicyVersion",
                        terms.underwritingPolicyVersion()
                )
        );
    }
}
