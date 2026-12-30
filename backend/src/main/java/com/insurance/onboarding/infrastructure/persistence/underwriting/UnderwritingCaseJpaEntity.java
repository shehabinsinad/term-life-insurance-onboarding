package com.insurance.onboarding.infrastructure.persistence.underwriting;

import com.insurance.onboarding.domain.underwriting
        .UnderwritingFailureReason;

import jakarta.persistence.*;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Persistence representation of an underwriting case.
 *
 * Domain behaviour remains in UnderwritingCase.
 */
@Entity
@Table(name = "underwriting_cases")
public class UnderwritingCaseJpaEntity {

    @Id
    @Column(name = "proposal_id", nullable = false)
    private UUID proposalId;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "attempt_started_at")
    private Instant attemptStartedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_failure_reason", length = 40)
    private UnderwritingFailureReason lastFailureReason;

    @Column(name = "last_failure_attempt")
    private Integer lastFailureAttempt;

    @Column(name = "last_failure_at")
    private Instant lastFailureAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "assessment", columnDefinition = "jsonb")
    private String assessment;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected UnderwritingCaseJpaEntity() {
        // Required by JPA.
    }

    UnderwritingCaseJpaEntity(
            UUID proposalId,
            int attemptCount,
            Instant attemptStartedAt,
            UnderwritingFailureReason lastFailureReason,
            Integer lastFailureAttempt,
            Instant lastFailureAt,
            String assessment,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        this.proposalId = proposalId;
        this.attemptCount = attemptCount;
        this.attemptStartedAt = attemptStartedAt;
        this.lastFailureReason = lastFailureReason;
        this.lastFailureAttempt = lastFailureAttempt;
        this.lastFailureAt = lastFailureAt;
        this.assessment = assessment;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
    }

    public UUID getProposalId() {
        return proposalId;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public Instant getAttemptStartedAt() {
        return attemptStartedAt;
    }

    public UnderwritingFailureReason getLastFailureReason() {
        return lastFailureReason;
    }

    public Integer getLastFailureAttempt() {
        return lastFailureAttempt;
    }

    public Instant getLastFailureAt() {
        return lastFailureAt;
    }

    public String getAssessment() {
        return assessment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}