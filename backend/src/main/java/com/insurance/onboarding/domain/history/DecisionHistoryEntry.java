package com.insurance.onboarding.domain.history;

import com.insurance.onboarding.domain.proposal.ProposalId;

import java.time.Instant;
import java.util.Objects;

/**
 * Immutable historical record of a proposal-related
 * business event.
 *
 * The event payload contains an event-specific snapshot.
 */
public record DecisionHistoryEntry(
        ProposalId proposalId,
        DecisionEventType eventType,
        String details,
        Instant occurredAt
) {

    public DecisionHistoryEntry {

        Objects.requireNonNull(proposalId, "Proposal ID is required.");
        Objects.requireNonNull(eventType, "Decision event type is required.");
        Objects.requireNonNull(occurredAt, "Event occurrence time is required.");

        if (details == null || details.isBlank()) {
            throw new IllegalArgumentException(
                    "Event details are required."
            );
        }
    }

    /**
     * Excludes event payloads because snapshots may
     * contain sensitive applicant information.
     */
    @Override
    public String toString() {
        return "DecisionHistoryEntry[proposalId="
                + proposalId
                + ", eventType=" + eventType
                + ", occurredAt=" + occurredAt
                + "]";
    }
}