package com.insurance.onboarding.infrastructure.persistence.history;

import com.insurance.onboarding.domain.history.DecisionEventType;

import jakarta.persistence.*;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "decision_history")
public class DecisionHistoryJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
            name = "proposal_id",
            nullable = false,
            updatable = false
    )
    private UUID proposalId;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "event_type",
            nullable = false,
            updatable = false,
            length = 50
    )
    private DecisionEventType eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(
            name = "details",
            nullable = false,
            updatable = false,
            columnDefinition = "jsonb"
    )
    private String details;

    @Column(
            name = "occurred_at",
            nullable = false,
            updatable = false
    )
    private Instant occurredAt;

    protected DecisionHistoryJpaEntity() {
        // Required by JPA.
    }

    public DecisionHistoryJpaEntity(
            UUID proposalId,
            DecisionEventType eventType,
            String details,
            Instant occurredAt
    ) {
        this.proposalId = proposalId;
        this.eventType = eventType;
        this.details = details;
        this.occurredAt = occurredAt;
    }

    public Long getId() {
        return id;
    }

    public UUID getProposalId() {
        return proposalId;
    }

    public DecisionEventType getEventType() {
        return eventType;
    }

    public String getDetails() {
        return details;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}