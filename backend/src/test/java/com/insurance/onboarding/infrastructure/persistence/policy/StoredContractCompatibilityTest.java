package com.insurance.onboarding.infrastructure.persistence.policy;

import com.insurance.onboarding.domain.offer.InsuranceOfferStatus;
import com.insurance.onboarding.domain.pricing.PaymentFrequency;
import com.insurance.onboarding.domain.pricing.PaymentSchedule;
import com.insurance.onboarding.domain.underwriting.CoverageExclusion;
import com.insurance.onboarding.infrastructure.persistence.offer.InsuranceOfferJpaEntity;
import com.insurance.onboarding.infrastructure.persistence.offer.InsuranceOfferPersistenceMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StoredContractCompatibilityTest {
    private static final Instant ISSUED_AT = Instant.parse("2028-02-29T06:30:00Z");

    // Authored as the stored V7 and V8 JSON formats, independently of the write mappers.
    private static final String OFFER_TERMS = """
            {
              "schemaVersion": 1,
              "pricingInput": {"sumAssured": 1000000, "entryAge": 30, "policyTerm": 5,
                               "smoker": false, "paymentFrequency": "MONTHLY"},
              "baseRatePerThousand": 1.50, "ageFactor": 1.00, "termFactor": 1.00, "smokerFactor": 1.00,
              "loadingPercentage": 50, "baseAnnualPremium": 1500.00, "standardAnnualPremium": 1500.00,
              "loadingAmount": 750.01, "annualPremium": 2250.01,
              "paymentSchedule": {"frequency": "MONTHLY", "regularInstallment": 187.50, "finalInstallment": 187.51},
              "exclusions": ["HAZARDOUS_ACTIVITIES"], "pricingVersion": "stored-v1",
              "underwritingPolicyVersion": "stored-policy-v1"
            }
            """;
    private static final String POLICY_TERMS = """
            {
              "schemaVersion": 1, "sumAssured": 1000000, "entryAge": 30, "policyTerm": 5,
              "smoker": false, "paymentFrequency": "MONTHLY", "baseRatePerThousand": 1.50,
              "ageFactor": 1.00, "termFactor": 1.00, "smokerFactor": 1.00, "loadingPercentage": 50,
              "baseAnnualPremium": 1500.00, "standardAnnualPremium": 1500.00, "loadingAmount": 750.01,
              "annualPremium": 2250.01, "regularInstallment": 187.50, "finalInstallment": 187.51,
              "exclusions": ["HAZARDOUS_ACTIVITIES"], "pricingVersion": "stored-v1",
              "underwritingPolicyVersion": "stored-policy-v1"
            }
            """;
    private static final String POLICYHOLDER = """
            {
              "schemaVersion": 1, "fullName": "Synthetic Policyholder", "dateOfBirth": "1998-02-28",
              "email": "synthetic@example.test", "phoneNumber": "9876543210", "address": "Synthetic address"
            }
            """;

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void readsTheV7OfferWithOriginalPricesAndInstallments() {
        var offer = new InsuranceOfferPersistenceMapper(json).toDomain(offerRow(OFFER_TERMS));
        var terms = offer.terms();
        assertThat(offer.status()).isEqualTo(InsuranceOfferStatus.OPEN);
        assertThat(terms.pricingInput().sumAssured().value().amount()).isEqualByComparingTo("1000000");
        assertThat(terms.exclusions()).containsExactly(CoverageExclusion.HAZARDOUS_ACTIVITIES);
        assertThat(terms.premiumBreakdown().loadingAmount().amount()).isEqualByComparingTo("750.01");
        assertStoredSchedule(terms.premiumBreakdown().paymentSchedule());
    }

    @Test
    void readsTheV8PolicyAndPolicyholderWithoutRecalculatingTheContract() {
        var policy = new PolicyPersistenceMapper(json).toDomain(policyRow(POLICY_TERMS));
        var terms = policy.terms();
        assertThat(terms.pricingInput().entryAge().years()).isEqualTo(30);
        assertThat(terms.exclusions()).containsExactly(CoverageExclusion.HAZARDOUS_ACTIVITIES);
        assertThat(terms.premiumBreakdown().loadingAmount().amount()).isEqualByComparingTo("750.01");
        assertStoredSchedule(terms.premiumBreakdown().paymentSchedule());
        assertThat(policy.policyholderDetails().fullName()).isEqualTo("Synthetic Policyholder");
        assertThat(policy.policyholderDetails().email()).isEqualTo("synthetic@example.test");
        assertThat(policy.period().commencementDate()).isEqualTo(LocalDate.of(2028, 2, 29));
        assertThat(policy.period().maturityDate()).isEqualTo(LocalDate.of(2033, 2, 28));
    }

    @Test
    void rejectsAnInconsistentStoredPolicySchedule() {
        String wrongInstallment = POLICY_TERMS.replace("\"finalInstallment\": 187.51", "\"finalInstallment\": 1.00");
        assertThatThrownBy(() -> new PolicyPersistenceMapper(json).toDomain(policyRow(wrongInstallment)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static void assertStoredSchedule(PaymentSchedule schedule) {
        assertThat(schedule.frequency()).isEqualTo(PaymentFrequency.MONTHLY);
        assertThat(schedule.installmentCount()).isEqualTo(12);
        assertThat(schedule.regularInstallment().amount()).isEqualByComparingTo("187.50");
        assertThat(schedule.finalInstallment().amount()).isEqualByComparingTo("187.51");
        assertThat(schedule.annualTotal().amount()).isEqualByComparingTo("2250.01");
    }

    private static InsuranceOfferJpaEntity offerRow(String terms) {
        var row = mock(InsuranceOfferJpaEntity.class);
        when(row.getId()).thenReturn(UUID.randomUUID());
        when(row.getProposalId()).thenReturn(UUID.randomUUID());
        when(row.getStatus()).thenReturn(InsuranceOfferStatus.OPEN);
        when(row.getTerms()).thenReturn(terms);
        when(row.getCreatedAt()).thenReturn(ISSUED_AT);
        when(row.getUpdatedAt()).thenReturn(ISSUED_AT);
        when(row.getVersion()).thenReturn(0L);
        return row;
    }

    private static PolicyJpaEntity policyRow(String terms) {
        return new PolicyJpaEntity(UUID.randomUUID(), "TL-2028-000001",
                UUID.randomUUID(), UUID.randomUUID(), POLICYHOLDER, terms, 5,
                LocalDate.of(2028, 2, 29), LocalDate.of(2033, 2, 28), ISSUED_AT);
    }
}
