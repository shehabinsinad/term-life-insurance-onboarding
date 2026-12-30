package com.insurance.onboarding.application.history;

import com.insurance.onboarding.domain.history.DecisionEventType;

import java.util.Objects;
import java.util.Set;

/**
 * Defines which decision history events may be
 * disclosed through applicant-facing responses.
 *
 * New internal event types are hidden by default.
 */
public final class ApplicantHistoryVisibilityPolicy {

    private static final Set<DecisionEventType> VISIBLE_EVENTS =
            Set.of(
                    DecisionEventType.DRAFT_CREATED,
                    DecisionEventType.DRAFT_EXPIRED,
                    DecisionEventType.SUBMITTED,
                    DecisionEventType.VALIDATION_PASSED,
                    DecisionEventType.VALIDATION_FAILED,
                    DecisionEventType.REOPENED_FOR_CORRECTION,
                    DecisionEventType.UNDERWRITING_ASSESSMENT_COMPLETED,
                    DecisionEventType.UNDERWRITING_PENDING,
                    DecisionEventType.INSURANCE_OFFER_CREATED,
                    DecisionEventType.INSURANCE_OFFER_WITHDRAWN,
                    DecisionEventType.WITHDRAWN,
                    DecisionEventType.INSURANCE_OFFER_ACCEPTED,
                    DecisionEventType.INSURANCE_OFFER_REJECTED,
                    DecisionEventType.POLICY_ISSUED
            );

    private ApplicantHistoryVisibilityPolicy() {}

    public static boolean isVisible(DecisionEventType eventType) {
        Objects.requireNonNull(eventType);
        return VISIBLE_EVENTS.contains(eventType);
    }
}