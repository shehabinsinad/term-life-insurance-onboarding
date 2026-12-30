package com.insurance.onboarding.domain.proposal;

import com.insurance.onboarding.domain.offer.InsuranceOffer;
import com.insurance.onboarding.domain.offer.InsuranceOfferId;
import com.insurance.onboarding.domain.offer.InsuranceOfferStatus;
import com.insurance.onboarding.domain.offer.InvalidInsuranceOfferOperationException;
import com.insurance.onboarding.domain.policy.Policy;
import com.insurance.onboarding.domain.policy.PolicyId;
import com.insurance.onboarding.domain.policy.PolicyNumber;
import com.insurance.onboarding.domain.pricing.PaymentFrequency;
import com.insurance.onboarding.domain.pricing.PremiumCalculator;
import com.insurance.onboarding.domain.pricing.PricingInput;
import com.insurance.onboarding.domain.shared.Age;
import com.insurance.onboarding.domain.underwriting.*;
import com.insurance.onboarding.integration.support.ProposalTestData;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import static com.insurance.onboarding.domain.proposal.ProposalStatus.ACCEPTED;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ProposalLifecycleTest {
    private static final Instant NOW = Instant.parse("2026-11-29T10:00:00Z");

    @Test
    void rejectsAnOfferResponseAfterRejection() {
        var offer = openOffer(ProposalId.generate());
        offer.reject(NOW.plusSeconds(1));
        assertThrows(InvalidInsuranceOfferOperationException.class, () -> offer.accept(NOW.plusSeconds(2)));
        assertThrows(InvalidInsuranceOfferOperationException.class, () -> offer.withdraw(NOW.plusSeconds(2)));
        assertEquals(InsuranceOfferStatus.REJECTED, offer.status());
        assertEquals(NOW.plusSeconds(1), offer.respondedAt());
    }

    @Test
    void requiresAnAcceptedOfferBelongingToTheProposalBeforeIssuance() {
        var applicant = ProposalTestData.validProposal().toProposalDetails().applicantDetails();
        var proposal = Proposal.restore(ProposalId.generate(), applicant, ACCEPTED, NOW.minusSeconds(10), NOW);
        var offer = openOffer(proposal.getId());
        Instant issuedAt = NOW.plusSeconds(1);
        var policyNumber = PolicyNumber.of(2026, 1);

        assertThrows(IllegalStateException.class,
                () -> Policy.issue(PolicyId.generate(), policyNumber, proposal, offer, issuedAt));
        proposal.recordOfferAccepted(issuedAt);
        assertEquals("Insurance offer has not been accepted", assertThrows(IllegalStateException.class,
                () -> Policy.issue(PolicyId.generate(), policyNumber, proposal, offer, issuedAt)).getMessage());
        var unrelatedOffer = openOffer(ProposalId.generate());
        unrelatedOffer.accept(issuedAt);
        assertEquals("Proposal and insurance offer do not match", assertThrows(IllegalStateException.class,
                () -> Policy.issue(PolicyId.generate(), policyNumber, proposal, unrelatedOffer, issuedAt)).getMessage());
    }

    private InsuranceOffer openOffer(ProposalId proposalId) {
        var estimate = new RiskEstimation(new RiskScore(20),
                List.of(new RiskFactor("age", new BigDecimal("2.5"))), "test-model");
        var assessment = new UnderwritingDecisionPolicy().assess(estimate, Set.of(), NOW);
        var input = new PricingInput(SumAssured.of(new BigDecimal("500000")), new Age(30), 20, false,
                PaymentFrequency.MONTHLY);
        return InsuranceOffer.create(InsuranceOfferId.generate(), proposalId, assessment,
                new PremiumCalculator().calculate(input, assessment), NOW);
    }

    private Proposal createDraft() {
        ApplicantDetails applicant = new ApplicantDetails(
                "Test Applicant",
                new ContactDetails("test@example.com", "9876543210")
        );

        return Proposal.createDraft(ProposalId.generate(), applicant, NOW);
    }

    @Test
    void V10_shouldPreventUnderwritingBeforeValidation() {
        Proposal proposal = createDraft();

        assertThrows(
                InvalidProposalOperationException.class,
                () -> proposal.startUnderwriting(NOW)
        );

        assertEquals(ProposalStatus.DRAFT, proposal.getStatus());
    }

}
