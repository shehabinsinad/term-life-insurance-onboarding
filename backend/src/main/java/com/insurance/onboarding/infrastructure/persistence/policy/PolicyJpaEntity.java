package com.insurance.onboarding.infrastructure.persistence.policy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Persistence representation of an issued policy.
 *
 * Issued policy records are immutable within the
 * current onboarding scope.
 */
@Entity
@Immutable
@Table(name = "policies")
public class PolicyJpaEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(
            name = "policy_number",
            nullable = false,
            updatable = false,
            length = 28
    )
    private String policyNumber;

    @Column(
            name = "proposal_id",
            nullable = false,
            updatable = false
    )
    private UUID proposalId;

    @Column(
            name = "offer_id",
            nullable = false,
            updatable = false
    )
    private UUID offerId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(
            name = "policyholder_details",
            columnDefinition = "jsonb",
            nullable = false,
            updatable = false
    )
    private String policyholderDetails;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(
            name = "terms",
            columnDefinition = "jsonb",
            nullable = false,
            updatable = false
    )
    private String terms;

    @Column(
            name = "policy_term",
            nullable = false,
            updatable = false
    )
    private int policyTerm;

    @Column(
            name = "commencement_date",
            nullable = false,
            updatable = false
    )
    private LocalDate commencementDate;

    @Column(
            name = "maturity_date",
            nullable = false,
            updatable = false
    )
    private LocalDate maturityDate;

    @Column(
            name = "issued_at",
            nullable = false,
            updatable = false
    )
    private Instant issuedAt;

    protected PolicyJpaEntity() {
        // Required by JPA.
    }

    public PolicyJpaEntity(
            UUID id,
            String policyNumber,
            UUID proposalId,
            UUID offerId,
            String policyholderDetails,
            String terms,
            int policyTerm,
            LocalDate commencementDate,
            LocalDate maturityDate,
            Instant issuedAt
    ) {
        this.id = id;
        this.policyNumber = policyNumber;
        this.proposalId = proposalId;
        this.offerId = offerId;
        this.policyholderDetails = policyholderDetails;
        this.terms = terms;
        this.policyTerm = policyTerm;
        this.commencementDate = commencementDate;
        this.maturityDate = maturityDate;
        this.issuedAt = issuedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getPolicyNumber() {
        return policyNumber;
    }

    public UUID getProposalId() {
        return proposalId;
    }

    public UUID getOfferId() {
        return offerId;
    }

    public String getPolicyholderDetails() {
        return policyholderDetails;
    }

    public String getTerms() {
        return terms;
    }

    public int getPolicyTerm() {
        return policyTerm;
    }

    public LocalDate getCommencementDate() {
        return commencementDate;
    }

    public LocalDate getMaturityDate() {
        return maturityDate;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    @Override
    public String toString() {
        return "PolicyJpaEntity[REDACTED]";
    }
}