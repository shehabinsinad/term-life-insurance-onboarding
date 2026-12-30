package com.insurance.onboarding.application.view;



import com.insurance.onboarding.domain.policy.Policy;

import com.insurance.onboarding.domain.pricing.PremiumBreakdown;
import com.insurance.onboarding.domain.pricing.PricingInput;

import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Projects persisted policy information into
 * the applicant-facing response contract.
 *
 * No underwriting or premium recalculation occurs.
 */
@Component
public class ApplicantPolicyMapper {

    private final ApplicantCoverageExclusionMapper exclusionMapper;

    public ApplicantPolicyMapper(ApplicantCoverageExclusionMapper exclusionMapper) {
        this.exclusionMapper = Objects.requireNonNull(exclusionMapper);
    }

    public ApplicantPolicyView map(Policy policy) {

        Objects.requireNonNull(policy);

        PremiumBreakdown premium = policy.terms().premiumBreakdown();
        PricingInput input = premium.input();

        return new ApplicantPolicyView(
                policy.policyNumber().value(),
                input.sumAssured().value().amount(),
                input.policyTerm(),
                input.entryAge().years(),
                policy.period().commencementDate(),
                policy.period().maturityDate(),
                policy.issuedAt(),
                ApplicantPremiumView.from(premium),
                exclusionMapper.map(policy.terms().exclusions())
        );
    }
}
