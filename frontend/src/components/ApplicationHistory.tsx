import { formatBusinessTimestamp } from "../utils/formatters";

import type {
  DecisionEventType,
  DecisionHistoryEntry,
} from "../types/proposal";

interface ApplicationHistoryProps {
  history: DecisionHistoryEntry[];
}

interface EventPresentation {
  label: string;
  description: string;
  className: string;
}

/**
 * Explicitly approved applicant-facing history events.
 *
 * Technical underwriting attempts and internal
 * failure details must not be presented here.
 */
const EVENT_PRESENTATIONS: Record<
  DecisionEventType,
  EventPresentation
> = {
  DRAFT_CREATED: {
    label: "Draft created",
    description:
      "Your application was saved as a draft.",
    className: "",
  },

  DRAFT_EXPIRED: {
    label: "Draft expired",
    description:
      "Your saved draft expired due to inactivity.",
    className: "history-neutral",
  },

  SUBMITTED: {
    label: "Application submitted",
    description:
      "Your completed application was received.",
    className: "",
  },

  VALIDATION_PASSED: {
    label: "Eligibility validation completed",
    description:
      "Your application passed the required business checks.",
    className: "history-success",
  },

  VALIDATION_FAILED: {
    label: "Validation issues identified",
    description:
      "Some application information requires correction.",
    className: "history-failure",
  },

  REOPENED_FOR_CORRECTION: {
    label: "Application reopened for correction",
    description:
      "Your application was reopened to allow corrections.",
    className: "",
  },

  UNDERWRITING_ASSESSMENT_COMPLETED: {
    label: "Underwriting assessment completed",
    description:
      "An underwriting decision was recorded for your application.",
    className: "history-neutral",
  },

  UNDERWRITING_PENDING: {
    label: "Assessment pending",
    description:
      "The automated assessment could not be completed.",
    className: "history-warning",
  },

  INSURANCE_OFFER_CREATED: {
    label: "Insurance offer generated",
    description:
      "Proposed insurance terms were generated for your application.",
    className: "history-success",
  },

  INSURANCE_OFFER_ACCEPTED: {
    label: "Insurance offer accepted",
    description:
      "You accepted the offered coverage, premium and applicable exclusions.",
    className: "history-success",
  },

  INSURANCE_OFFER_REJECTED: {
    label: "Insurance offer rejected",
    description:
      "You declined the insurance offer. No policy was issued.",
    className: "history-neutral",
  },

  INSURANCE_OFFER_WITHDRAWN: {
    label: "Insurance offer withdrawn",
    description:
      "The associated insurance offer was withdrawn.",
    className: "history-neutral",
  },

  POLICY_ISSUED: {
    label: "Policy issued",
    description:
      "Your prototype insurance policy was issued successfully.",
    className: "history-success",
  },

  WITHDRAWN: {
    label: "Application withdrawn",
    description:
      "Your application was withdrawn and closed.",
    className: "history-neutral",
  },
};

/**
 * New or unexpected event types are hidden until
 * explicitly approved for applicant disclosure.
 */
function isVisibleEvent(
  event: DecisionHistoryEntry
): boolean {
  return Object.prototype.hasOwnProperty.call(
    EVENT_PRESENTATIONS,
    event.eventType
  );
}

export default function ApplicationHistory({
  history,
}: ApplicationHistoryProps) {
  /*
   * Preserve the authoritative event ordering
   * supplied by the backend.
   */
  const visibleHistory = history.filter(isVisibleEvent);

  return (
    <section
      className="application-card application-history"
      aria-label="Application history"
    >
      <h2>Application history</h2>

      <p className="history-introduction">
        Review the recorded milestones of your
        application.
      </p>

      {visibleHistory.length === 0 ? (
        <p className="field-hint">
          No application history is available yet.
        </p>
      ) : (
        <ol className="history-timeline">
          {visibleHistory.map((event, index) => {
            const presentation =
              EVENT_PRESENTATIONS[event.eventType];

            const formattedTime =
              formatBusinessTimestamp(event.occurredAt);

            return (
              <li
                key={`${event.eventType}-${event.occurredAt}-${index}`}
                className={`history-event ${presentation.className}`}
              >
                <strong>
                  {presentation.label}
                </strong>

                <p className="history-description">
                  {presentation.description}
                </p>

                {formattedTime !== null ? (
                  <time dateTime={event.occurredAt}>
                    {formattedTime}
                  </time>
                ) : (
                  <span className="history-time-unavailable">
                    Timestamp unavailable
                  </span>
                )}
              </li>
            );
          })}
        </ol>
      )}
    </section>
  );
}
