package com.insurance.onboarding.infrastructure.persistence.policy;

import com.insurance.onboarding.domain.offer.InsuranceOfferId;

import com.insurance.onboarding.domain.policy.Policy;
import com.insurance.onboarding.domain.policy.PolicyId;
import com.insurance.onboarding.domain.policy.PolicyNumber;
import com.insurance.onboarding.domain.policy.PolicyPeriod;

import com.insurance.onboarding.domain.proposal.ProposalId;

import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Maps immutable issued policies between the
 * domain and relational persistence representations.
 */
@Component
public class PolicyPersistenceMapper {

    private final JsonMapper jsonMapper;

    public PolicyPersistenceMapper(JsonMapper jsonMapper) {
        this.jsonMapper = Objects.requireNonNull(jsonMapper);
    }

    public PolicyJpaEntity toEntity(Policy policy) {

        Objects.requireNonNull(policy);

        String policyholderSnapshot = jsonMapper.writeValueAsString(
                        PolicyholderDetailsJson.from(policy.policyholderDetails())
                );

        String termsSnapshot = jsonMapper.writeValueAsString(
                        PolicyTermsJson.from(policy.terms())
                );

        return new PolicyJpaEntity(

                policy.id().value(),
                policy.policyNumber().value(),
                policy.proposalId().value(),
                policy.offerId().value(),
                policyholderSnapshot,
                termsSnapshot,
                policy.period().policyTerm(),
                policy.period().commencementDate(),
                policy.period().maturityDate(),
                policy.issuedAt().truncatedTo(ChronoUnit.MICROS)
        );
    }

    public Policy toDomain(PolicyJpaEntity entity) {

        Objects.requireNonNull(entity);

        PolicyholderDetailsJson policyholderSnapshot = jsonMapper.readValue(
                entity.getPolicyholderDetails(),
                PolicyholderDetailsJson.class
        );

        PolicyTermsJson termsSnapshot = jsonMapper.readValue(
                entity.getTerms(),
                PolicyTermsJson.class
        );

        var policyholder = policyholderSnapshot.toDomain();
        var terms = termsSnapshot.toDomain();

        /*
         * The relational policy term must agree
         * with the original contractual snapshot.
         */
        if (entity.getPolicyTerm() != terms.pricingInput().policyTerm()) {
            throw new IllegalStateException(
                    "Persisted policy term is inconsistent"
            );
        }

        PolicyPeriod period = new PolicyPeriod(
                entity.getCommencementDate(),
                entity.getMaturityDate(),
                entity.getPolicyTerm()
        );

        return Policy.reconstitute(
                new PolicyId(entity.getId()),
                new PolicyNumber(entity.getPolicyNumber()),
                new ProposalId(entity.getProposalId()),
                new InsuranceOfferId(entity.getOfferId()),

                policyholder,
                terms,
                period,
                entity.getIssuedAt()
        );
    }
}