package com.insurance.onboarding.infrastructure.persistence.underwriting;

import com.insurance.onboarding.domain.proposal.ProposalId;
import com.insurance.onboarding.domain.underwriting
        .UnderwritingAssessment;
import com.insurance.onboarding.domain.underwriting
        .UnderwritingCase;
import com.insurance.onboarding.domain.underwriting
        .UnderwritingFailure;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Translates underwriting aggregates to and from
 * their infrastructure persistence representations.
 */
@Component
public class UnderwritingCaseMapper {

    private final JsonMapper jsonMapper;

    public UnderwritingCaseMapper(JsonMapper jsonMapper) {
        this.jsonMapper = Objects.requireNonNull(jsonMapper);
    }

    public UnderwritingCaseJpaEntity toJpaEntity(
            UnderwritingCase underwritingCase
    ) {

        Objects.requireNonNull(underwritingCase);

        UnderwritingFailure failure = underwritingCase.getLastFailure();

        return new UnderwritingCaseJpaEntity(
                underwritingCase.getProposalId().value(),
                underwritingCase.getAttemptCount(),

                databaseTimestamp(underwritingCase.getAttemptStartedAt()),

                failure == null
                        ? null
                        : failure.reason(),

                failure == null
                        ? null
                        : failure.attemptNumber(),

                failure == null
                        ? null
                        : databaseTimestamp(
                        failure.occurredAt()
                ),

                serializeAssessment(underwritingCase.getAssessment()),
                databaseTimestamp(underwritingCase.getCreatedAt()),
                databaseTimestamp(underwritingCase.getUpdatedAt()),
                underwritingCase.getVersion()
        );
    }

    public UnderwritingCase toDomain(
            UnderwritingCaseJpaEntity entity
    ) {

        Objects.requireNonNull(entity);

        return UnderwritingCase.reconstitute(new ProposalId(entity.getProposalId()),

                entity.getAttemptCount(),
                entity.getAttemptStartedAt(),

                restoreFailure(entity),
                deserializeAssessment(entity.getAssessment()),

                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion()
        );
    }

    private UnderwritingFailure restoreFailure(
            UnderwritingCaseJpaEntity entity
    ) {

        var reason = entity.getLastFailureReason();
        var attempt = entity.getLastFailureAttempt();
        var occurredAt = entity.getLastFailureAt();

        if (reason == null
                && attempt == null
                && occurredAt == null) {

            return null;
        }

        if (reason == null
                || attempt == null
                || occurredAt == null) {

            throw new IllegalStateException(
                    "Persisted underwriting failure is incomplete."
            );
        }

        return new UnderwritingFailure(
                attempt,
                reason,
                occurredAt
        );
    }

    private String serializeAssessment(
            UnderwritingAssessment assessment
    ) {

        if (assessment == null) {
            return null;
        }

        return jsonMapper.writeValueAsString(
                UnderwritingAssessmentJson.fromDomain(assessment)
        );
    }

    private UnderwritingAssessment deserializeAssessment(String json) {

        if (json == null) {
            return null;
        }

        UnderwritingAssessmentJson snapshot = jsonMapper.readValue(
                json,
                UnderwritingAssessmentJson.class
        );

        if (snapshot == null) {
            throw new IllegalStateException(
                    "Persisted assessment must be a JSON object."
            );
        }

        return snapshot.toDomain();
    }

    private Instant databaseTimestamp(Instant value) {

        return value == null
                ? null
                : value.truncatedTo(ChronoUnit.MICROS);
    }
}