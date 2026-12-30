package com.insurance.onboarding.infrastructure.persistence.history;

import com.insurance.onboarding.application.underwriting
        .SubmissionAssessmentDateResolver;

import com.insurance.onboarding.domain.history.DecisionEventType;
import com.insurance.onboarding.domain.history.DecisionHistoryEntry;
import com.insurance.onboarding.domain.history.DecisionHistoryRepository;

import com.insurance.onboarding.domain.proposal.ProposalId;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Resolves underwriting entry-age evidence from
 * successful proposal validation history.
 */
@Component
public final class HistorySubmissionAssessmentDateResolver
        implements SubmissionAssessmentDateResolver {

    private final DecisionHistoryRepository historyRepository;
    private final JsonMapper jsonMapper;

    public HistorySubmissionAssessmentDateResolver(
            DecisionHistoryRepository historyRepository,
            JsonMapper jsonMapper
    ) {
        this.historyRepository = Objects.requireNonNull(historyRepository);
        this.jsonMapper = Objects.requireNonNull(jsonMapper);
    }

    @Override
    public LocalDate resolve(ProposalId proposalId) {

        Objects.requireNonNull(proposalId);

        DecisionHistoryEntry entry = historyRepository.findLatest(
                proposalId,
                DecisionEventType.VALIDATION_PASSED
        ).orElseThrow(
                () -> new IllegalStateException(
                        "Successful validation evidence is missing"
                )
        );

        try {
            JsonNode details = jsonMapper.readTree(entry.details());
            JsonNode assessmentDate = details.get("assessmentDate");

            if (assessmentDate == null || !assessmentDate.isString()) {

                throw new IllegalStateException(
                        "Assessment date evidence is missing"
                );
            }

            return LocalDate.parse(assessmentDate.asString());

        } catch (RuntimeException exception) {
            throw new IllegalStateException(
                    "Successful validation evidence is invalid"
            );
        }
    }
}