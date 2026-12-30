package com.insurance.onboarding.infrastructure.underwriting;

import com.insurance.onboarding.application.offer.InsuranceOfferFactory;
import com.insurance.onboarding.application.offer.PricingInputMapper;
import com.insurance.onboarding.application.history.DecisionHistoryService;
import com.insurance.onboarding.application.underwriting.*;
import com.insurance.onboarding.application.view.*;
import com.insurance.onboarding.domain.offer
        .InsuranceOfferRepository;
import com.insurance.onboarding.domain.pricing
        .PremiumCalculator;
import com.insurance.onboarding.domain.proposal
        .ProposalRepository;
import com.insurance.onboarding.domain.underwriting.CoverageExclusionPolicy;
import com.insurance.onboarding.domain.underwriting.MandatoryMedicalReferralPolicy;
import com.insurance.onboarding.domain.underwriting
        .UnderwritingCaseRepository;
import com.insurance.onboarding.domain.underwriting.UnderwritingDecisionPolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires underwriting application services with their
 * domain policies and infrastructure dependencies.
 */
@Configuration
@EnableConfigurationProperties({

        UnderwritingRecoveryProperties.class,

        UnderwritingExecutionProperties.class
})
public class UnderwritingConfiguration {

    @Bean
    public UnderwritingComputationService underwritingComputationService(

            MlRiskFeatureMapper featureMapper,
            RiskEstimationGateway riskEstimationGateway,
            MlPredictionValidator predictionValidator

    ) {

        return new UnderwritingComputationService(

                new MandatoryMedicalReferralPolicy(),
                featureMapper,
                riskEstimationGateway,
                predictionValidator,
                new CoverageExclusionPolicy(),
                new UnderwritingDecisionPolicy(),
                Clock.systemUTC()
        );
    }

    @Bean
    public PricingInputMapper pricingInputMapper() {
        return new PricingInputMapper();
    }

    @Bean
    public InsuranceOfferFactory insuranceOfferFactory(
            PricingInputMapper pricingInputMapper
    ) {

        return new InsuranceOfferFactory(
                pricingInputMapper,
                new PremiumCalculator()
        );
    }

    @Bean
    public UnderwritingDecisionEvidenceMapper
    underwritingDecisionEvidenceMapper() {

        return new UnderwritingDecisionEvidenceMapper();
    }

    @Bean
    public UnderwritingStateService underwritingStateService(
            ProposalRepository proposalRepository,
            UnderwritingCaseRepository caseRepository,
            SubmissionAssessmentDateResolver dateResolver,
            InsuranceOfferRepository offerRepository,
            InsuranceOfferFactory offerFactory,
            UnderwritingDecisionEvidenceMapper evidenceMapper,
            DecisionHistoryService historyService
    ) {
        return new UnderwritingStateService(proposalRepository, caseRepository, dateResolver,
                offerRepository, offerFactory, evidenceMapper, historyService, Clock.systemUTC());
    }

    @Bean
    public UnderwritingProcessingService underwritingProcessingService(
            UnderwritingStateService stateService,
            UnderwritingComputationService computationService
    ) {
        return new UnderwritingProcessingService(stateService, computationService);
    }
    @Bean
    public ApplicantRiskFactorMapper applicantRiskFactorMapper() {

        return new ApplicantRiskFactorMapper();
    }

    @Bean
    public ApplicantCoverageExclusionMapper
    applicantCoverageExclusionMapper() {

        return new ApplicantCoverageExclusionMapper();
    }

    @Bean
    public ApplicantInsuranceOfferMapper applicantInsuranceOfferMapper(

            ApplicantCoverageExclusionMapper exclusionMapper

    ) {

        return new ApplicantInsuranceOfferMapper(exclusionMapper);
    }

    @Bean
    public ApplicantUnderwritingProjectionService
    applicantUnderwritingProjectionService(

            ApplicantRiskFactorMapper riskFactorMapper,
            ApplicantInsuranceOfferMapper offerMapper

    ) {

        return new ApplicantUnderwritingProjectionService(

                riskFactorMapper,
                offerMapper
        );
    }

    @Bean
    public ApplicantUnderwritingQueryService applicantUnderwritingQueryService(

            UnderwritingCaseRepository caseRepository,
            InsuranceOfferRepository offerRepository,
            ApplicantUnderwritingProjectionService projectionService

    ) {

        return new ApplicantUnderwritingQueryService(

                caseRepository,
                offerRepository,
                projectionService
        );
    }
}