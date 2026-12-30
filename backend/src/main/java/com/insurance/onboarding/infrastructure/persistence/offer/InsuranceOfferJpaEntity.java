package com.insurance.onboarding.infrastructure.persistence.offer;

import com.insurance.onboarding.domain.offer.InsuranceOffer;
import com.insurance.onboarding.domain.offer.InsuranceOfferStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Persistence representation of the InsuranceOffer aggregate.
 *
 * Commercial terms are stored as an immutable JSON snapshot,
 * while lifecycle information remains relational.
 */
@Entity
@Table(name = "insurance_offers")
public class InsuranceOfferJpaEntity {

    @Id
    @Column(
            name = "id",
            nullable = false,
            updatable = false
    )
    private UUID id;

    @Column(
            name = "proposal_id",
            nullable = false,
            unique = true,
            updatable = false
    )
    private UUID proposalId;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "status",
            nullable = false,
            length = 20
    )
    private InsuranceOfferStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(
            name = "terms",
            nullable = false,
            columnDefinition = "jsonb",
            updatable = false
    )
    private String terms;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    @Column(
            name = "updated_at",
            nullable = false
    )
    private Instant updatedAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Version
    @Column(
            name = "version",
            nullable = false
    )
    private Long version;

    protected InsuranceOfferJpaEntity() {
        // Required by JPA.
    }

    InsuranceOfferJpaEntity(
            UUID id,
            UUID proposalId,
            InsuranceOfferStatus status,
            String terms,
            Instant createdAt,
            Instant updatedAt,
            Instant respondedAt,
            Long version
    ) {

        this.id = id;
        this.proposalId = proposalId;
        this.status = status;
        this.terms = terms;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.respondedAt = respondedAt;
        this.version = version;
    }

    public UUID getId() {
        return id;
    }

    public UUID getProposalId() {
        return proposalId;
    }

    public InsuranceOfferStatus getStatus() {
        return status;
    }

    public String getTerms() {
        return terms;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getRespondedAt() {
        return respondedAt;
    }

    public Long getVersion() {
        return version;
    }

    /**
     * Applies mutable lifecycle information from a validated
     * domain aggregate to the managed persistence entity.
     *
     * Immutable commercial terms and the Hibernate-managed
     * version are deliberately left unchanged.
     */
    void updateLifecycle(InsuranceOffer offer) {

        Objects.requireNonNull(
                offer,
                "Insurance offer is required"
        );

        this.status = offer.status();

        this.updatedAt = offer.updatedAt()
                .truncatedTo(java.time.temporal.ChronoUnit.MICROS);

        this.respondedAt = offer.respondedAt() == null
                ? null
                : offer.respondedAt()
                .truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    }
}