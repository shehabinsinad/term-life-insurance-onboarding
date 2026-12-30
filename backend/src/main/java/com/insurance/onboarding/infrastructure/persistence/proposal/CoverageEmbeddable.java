package com.insurance.onboarding.infrastructure.persistence.proposal;

import com.insurance.onboarding.domain.proposal.CoverageRequirements;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class CoverageEmbeddable {

    @Column(name = "sum_assured")
    private BigDecimal sumAssured;

    @Column(name = "policy_term")
    private Integer policyTerm;

    @Column(name = "payment_frequency", length = 30)
    private String paymentFrequency;

    protected CoverageEmbeddable() {}

    public CoverageEmbeddable(CoverageRequirements coverage) {
        this.sumAssured = coverage.sumAssured();
        this.policyTerm = coverage.policyTerm();
        this.paymentFrequency = coverage.paymentFrequency();
    }

    public CoverageRequirements toDomain() {
        return new CoverageRequirements(
                sumAssured,
                policyTerm,
                paymentFrequency
        );
    }
}