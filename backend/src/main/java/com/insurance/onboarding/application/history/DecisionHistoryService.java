package com.insurance.onboarding.application.history;

import com.insurance.onboarding.domain.history.DecisionEventType;
import com.insurance.onboarding.domain.history.DecisionHistoryEntry;
import com.insurance.onboarding.domain.history.DecisionHistoryRepository;
import com.insurance.onboarding.domain.proposal.ProposalId;
import com.insurance.onboarding.domain.proposal.ProposalStatus;
import com.insurance.onboarding.domain.proposal.validation
        .ValidationError;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class DecisionHistoryService {

    private final DecisionHistoryRepository historyRepository;
    private final JsonMapper jsonMapper;

    public DecisionHistoryService(
            DecisionHistoryRepository historyRepository,
            JsonMapper jsonMapper
    ) {
        this.historyRepository = historyRepository;
        this.jsonMapper = jsonMapper;
    }

    /**
     * Records a business event within the transaction
     * responsible for the associated proposal change.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            ProposalId proposalId,
            DecisionEventType eventType,
            Map<String, ?> details,
            Instant occurredAt
    ) {
        String snapshot = jsonMapper.writeValueAsString(details);

        DecisionHistoryEntry entry =
                new DecisionHistoryEntry(
                        proposalId,
                        eventType,
                        snapshot,
                        occurredAt
                );

        historyRepository.append(entry);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordDraftExpiration(
            ProposalId proposalId,
            Instant occurredAt
    ) {

        record(
                proposalId,
                DecisionEventType.DRAFT_EXPIRED,

                Map.of(
                        "previousStatus",
                        ProposalStatus.DRAFT.name(),

                        "status",
                        ProposalStatus.EXPIRED.name(),

                        "reason",
                        "DRAFT_INACTIVITY"
                ),

                occurredAt
        );
    }

    /**
     * Reads applicant-visible history and current validation errors without
     * exposing internal historical submission snapshots
     * or technical underwriting events.
     *
     * Authorization and proposal locking must already
     * have been completed by the calling use case.
     */
    @Transactional(
            propagation = Propagation.MANDATORY,
            readOnly = true
    )
    public ApplicantHistory readApplicantHistory(
            ProposalId proposalId,
            ProposalStatus status
    ) {

        List<DecisionHistoryEntry> entries =
                historyRepository.findByProposalId(proposalId);

        /*
         * Filter only the applicant-facing representation.
         * Internal audit history remains unchanged.
         */
        List<DecisionHistoryView> history =
                entries.stream()

                        .filter(entry ->
                                ApplicantHistoryVisibilityPolicy
                                        .isVisible(entry.eventType())
                        )

                        .map(entry ->
                                new DecisionHistoryView(
                                        entry.eventType(),
                                        entry.occurredAt()
                                )
                        )

                        .toList();

        /*
         * Current validation errors must be resolved
         * from the original, unfiltered history.
         */
        List<ValidationError> validationErrors =
                status == ProposalStatus.INVALID
                        ? findCurrentValidationErrors(entries)
                        : List.of();

        return new ApplicantHistory(history, validationErrors);
    }

    public record ApplicantHistory(
            List<DecisionHistoryView> events,
            List<ValidationError> validationErrors
    ) {}

    /**
     * Returns errors from the latest validation outcome.
     *
     * Older failed attempts must not be treated as
     * the current validation result.
     */
    private List<ValidationError> findCurrentValidationErrors(List<DecisionHistoryEntry> entries) {

        for (int index = entries.size() - 1;
             index >= 0;
             index--) {

            DecisionHistoryEntry entry = entries.get(index);

            if (entry.eventType() == DecisionEventType.VALIDATION_PASSED) {
                return List.of();
            }

            if (entry.eventType() == DecisionEventType.VALIDATION_FAILED) {

                JsonNode payload = jsonMapper.readTree(entry.details());
                JsonNode errors = payload.get("errors");

                if (errors == null || !errors.isArray()) {
                    throw new IllegalStateException("Invalid historical validation payload.");
                }

                ValidationError[] validationErrors =
                        jsonMapper.treeToValue(
                                errors,
                                ValidationError[].class
                        );
                return List.of(validationErrors);
            }
        }
        // Older applications may predate history recording.
        return List.of();
    }
}
