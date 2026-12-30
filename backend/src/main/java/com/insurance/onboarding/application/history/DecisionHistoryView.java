package com.insurance.onboarding.application.history;

import com.insurance.onboarding.domain.history.DecisionEventType;

import java.time.Instant;

/**
 * Applicant-facing representation of a historical event.
 *
 * Internal event payloads are deliberately excluded.
 */
public record DecisionHistoryView(
        DecisionEventType eventType,
        Instant occurredAt
) {}