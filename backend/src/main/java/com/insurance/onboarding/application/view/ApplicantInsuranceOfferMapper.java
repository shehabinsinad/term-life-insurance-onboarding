package com.insurance.onboarding.application.view;

import com.insurance.onboarding.domain.offer.InsuranceOffer;

import java.util.Objects;

/**
 * Projects the original persisted insurance offer.
 *
 * No pricing calculation is performed during retrieval.
 */
public class ApplicantInsuranceOfferMapper {

    private final ApplicantCoverageExclusionMapper exclusionMapper;

    public ApplicantInsuranceOfferMapper(ApplicantCoverageExclusionMapper exclusionMapper) {
        this.exclusionMapper = Objects.requireNonNull(exclusionMapper);
    }

    public ApplicantInsuranceOfferView map(InsuranceOffer offer) {

        Objects.requireNonNull(offer);

        var terms = offer.terms();
        var breakdown = terms.premiumBreakdown();
        var input = breakdown.input();
        var premiumView = ApplicantPremiumView.from(breakdown);

        return new ApplicantInsuranceOfferView(
                offer.status(),

                input.sumAssured()
                        .value()
                        .amount(),

                input.policyTerm(),

                input.entryAge()
                        .years(),

                offer.createdAt(),

                premiumView,

                exclusionMapper.map(terms.exclusions())
        );
    }
}
