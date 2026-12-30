package com.insurance.onboarding.infrastructure.persistence.offer;

import com.insurance.onboarding.domain.offer.InsuranceOffer;
import com.insurance.onboarding.domain.offer.InsuranceOfferId;
import com.insurance.onboarding.domain.offer.InsuranceOfferTerms;

import com.insurance.onboarding.domain.pricing.PaymentSchedule;
import com.insurance.onboarding.domain.pricing.PremiumBreakdown;
import com.insurance.onboarding.domain.pricing.PricingInput;

import com.insurance.onboarding.domain.proposal.ProposalId;
import com.insurance.onboarding.domain.proposal.SumAssured;

import com.insurance.onboarding.domain.shared.Age;
import com.insurance.onboarding.domain.shared.Money;

import com.insurance.onboarding.domain.underwriting.PremiumLoading;

import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Maps InsuranceOffer aggregates to and from their
 * PostgreSQL persistence representation.
 */
@Component
public final class InsuranceOfferPersistenceMapper {

    private final JsonMapper jsonMapper;

    public InsuranceOfferPersistenceMapper(JsonMapper jsonMapper) {

        this.jsonMapper = Objects.requireNonNull(
                jsonMapper,
                "JSON mapper is required"
        );
    }

    public InsuranceOfferJpaEntity toEntity(InsuranceOffer offer) {
        Objects.requireNonNull(
                offer,
                "Insurance offer is required"
        );

        return new InsuranceOfferJpaEntity(
                offer.id().value(),
                offer.proposalId().value(),
                offer.status(),
                serializeTerms(offer.terms()),
                truncateTimestamp(offer.createdAt()),
                truncateTimestamp(offer.updatedAt()),
                truncateTimestamp(offer.respondedAt()),
                offer.version()
        );
    }

    public InsuranceOffer toDomain(InsuranceOfferJpaEntity entity) {

        Objects.requireNonNull(
                entity,
                "Insurance offer entity is required"
        );

        return InsuranceOffer.reconstitute(
                new InsuranceOfferId(entity.getId()),
                new ProposalId(entity.getProposalId()),
                deserializeTerms(entity.getTerms()),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getRespondedAt(),
                entity.getVersion()
        );
    }

    String serializeTerms(InsuranceOfferTerms terms) {

        Objects.requireNonNull(
                terms,
                "Insurance offer terms are required"
        );

        try {
            InsuranceOfferTermsJson representation = toJsonRepresentation(terms);
            return jsonMapper.writeValueAsString(representation);

        } catch (RuntimeException exception) {
            throw new IllegalStateException(
                    "Unable to serialize insurance offer terms",
                    exception
            );
        }
    }

    InsuranceOfferTerms deserializeTerms(String json) {

        Objects.requireNonNull(
                json,
                "Insurance offer terms JSON is required"
        );

        try {
            InsuranceOfferTermsJson representation = jsonMapper.readValue(
                    json,
                    InsuranceOfferTermsJson.class
            );

            return toDomainTerms(representation);

        } catch (RuntimeException exception) {
            throw new IllegalStateException(
                    "Unable to reconstruct insurance offer terms",
                    exception
            );
        }
    }

    private InsuranceOfferTermsJson toJsonRepresentation(InsuranceOfferTerms terms) {

        PremiumBreakdown premium = terms.premiumBreakdown();
        PricingInput input = premium.input();
        PaymentSchedule schedule = premium.paymentSchedule();

        InsuranceOfferTermsJson.PricingInputJson inputJson =
                new InsuranceOfferTermsJson.PricingInputJson(
                        input.sumAssured().value().amount(),
                        input.entryAge().years(),
                        input.policyTerm(),
                        input.smoker(),
                        input.paymentFrequency()
                );

        InsuranceOfferTermsJson.PaymentScheduleJson scheduleJson =
                new InsuranceOfferTermsJson.PaymentScheduleJson(
                        schedule.frequency(),
                        schedule.regularInstallment().amount(),
                        schedule.finalInstallment().amount()
                );

        return new InsuranceOfferTermsJson(
                InsuranceOfferTermsJson.CURRENT_SCHEMA_VERSION,

                inputJson,

                premium.baseRatePerThousand(),
                premium.ageFactor(),
                premium.termFactor(),
                premium.smokerFactor(),
                premium.loading().percentage(),
                premium.baseAnnualPremium().amount(),
                premium.standardAnnualPremium().amount(),
                premium.loadingAmount().amount(),
                premium.annualPremium().amount(),

                scheduleJson,
                terms.exclusions(),
                terms.underwritingPolicyVersion(),
                premium.pricingVersion()
        );
    }

    private InsuranceOfferTerms toDomainTerms(
            InsuranceOfferTermsJson representation
    ) {

        Objects.requireNonNull(
                representation,
                "Stored offer terms are required"
        );

        if (!Integer.valueOf(InsuranceOfferTermsJson.CURRENT_SCHEMA_VERSION
        ).equals(representation.schemaVersion())) {

            throw new IllegalArgumentException(
                    "Unsupported insurance offer terms schema version"
            );
        }

        InsuranceOfferTermsJson.PricingInputJson inputJson =
                Objects.requireNonNull(
                    representation.pricingInput(),
                    "Stored pricing input is required"
            );

        InsuranceOfferTermsJson.PaymentScheduleJson scheduleJson =
                Objects.requireNonNull(
                        representation.paymentSchedule(),
                        "Stored payment schedule is required"
                );

        PricingInput input = new PricingInput(
                        SumAssured.of(inputJson.sumAssured()),
                        new Age(
                                Objects.requireNonNull(
                                        inputJson.entryAge(),
                                        "Stored entry age is required"
                                )
                        ),

                        Objects.requireNonNull(
                                inputJson.policyTerm(),
                                "Stored policy term is required"
                        ),

                        Objects.requireNonNull(
                                inputJson.smoker(),
                                "Stored smoker status is required"
                        ),

                        inputJson.paymentFrequency()
                );

        PremiumLoading loading = new PremiumLoading(
                        Objects.requireNonNull(
                                representation.loadingPercentage(),
                                "Stored premium loading is required"
                        )
                );

        PaymentSchedule schedule = new PaymentSchedule(
                        scheduleJson.frequency(),
                        new Money(scheduleJson.regularInstallment()),
                        new Money(scheduleJson.finalInstallment())
                );

        PremiumBreakdown premium = new PremiumBreakdown(
                        input,
                        representation.baseRatePerThousand(),
                        representation.ageFactor(),
                        representation.termFactor(),
                        representation.smokerFactor(),
                        loading,

                        new Money(representation.baseAnnualPremium()),
                        new Money(representation.standardAnnualPremium()),
                        new Money(representation.loadingAmount()),
                        new Money(representation.annualPremium()),

                        schedule,
                        representation.pricingVersion()
                );

        return new InsuranceOfferTerms(
                premium,
                representation.exclusions(),
                representation.underwritingPolicyVersion()
        );
    }

    private Instant truncateTimestamp(Instant timestamp) {

        return timestamp == null
                ? null
                : timestamp.truncatedTo(ChronoUnit.MICROS);
    }
}