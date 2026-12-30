import {
  useCallback,
  useEffect,
  useRef,
  useState,
} from "react";

import { ApiError } from "../api/proposalApi";

import type {
  ProposalStatus,
  ProposalView,
} from "../types/proposal";

const POLL_INTERVAL_MS = 2_000;
const REQUEST_TIMEOUT_MS = 10_000;
const MAX_CONSECUTIVE_FAILURES = 3;

interface UnderwritingPollingOptions {
  reference: string | null;
  status: ProposalStatus | null;
  enabled: boolean;
  resumeProposal: (reference: string, signal?: AbortSignal) => Promise<ProposalView>;
  onUpdate: (proposal: ProposalView) => void;
}

interface PollingState {
  reference: string | null;
  error: string | null;
  paused: boolean;
}

export function isUnderwritingInProgress(
  status: ProposalStatus | null
): boolean {
  return (
    status === "VALIDATED" ||
    status === "UNDER_UNDERWRITING"
  );
}

/**
 * Retrieves authoritative proposal state while
 * underwriting remains in progress.
 *
 * Polling does not initiate underwriting attempts
 * or modify the persisted proposal lifecycle.
 */
export function useUnderwritingPolling({
  reference,
  status,
  enabled,
  resumeProposal,
  onUpdate,
}: UnderwritingPollingOptions) {
  const [state, setState] = useState<PollingState>({
    reference: null,
    error: null,
    paused: false,
  });

  const [generation, setGeneration] = useState(0);

  const cancelRef = useRef<(() => void) | null>(null);

  /*
   * Derive eligibility rather than depending directly
   * on individual processing statuses.
   *
   * VALIDATED -> UNDER_UNDERWRITING should not
   * unnecessarily restart the polling cycle.
   */
  const shouldPoll =
    enabled &&
    reference !== null &&
    isUnderwritingInProgress(status);

  /**
   * Immediately cancels the current polling cycle,
   * including any scheduled or in-flight request.
   */
  const cancel = useCallback(() => {
    cancelRef.current?.();
  }, []);

  /**
   * Clears retrieval errors and starts a new
   * polling cycle when the proposal is eligible.
   */
  const retry = useCallback(() => {
    cancel();

    setState({
      reference,
      error: null,
      paused: false,
    });

    setGeneration((previous) => previous + 1);
  }, [cancel, reference]);

  useEffect(() => {
    if (!shouldPoll || !reference) {
      return;
    }

    const currentReference = reference;

    let stopped = false;
    let consecutiveFailures = 0;

    let nextPollTimer:
      | ReturnType<typeof setTimeout>
      | undefined;

    let requestTimeout:
      | ReturnType<typeof setTimeout>
      | undefined;

    let activeController: AbortController | null = null;

    /**
     * Stops this particular polling cycle.
     * Late responses must not update application state.
     */
    function stop() {
      stopped = true;

      clearTimeout(nextPollTimer);
      clearTimeout(requestTimeout);

      activeController?.abort();
      activeController = null;
    }

    cancelRef.current = stop;

    /**
     * Schedules the next request only after the
     * current request has finished.
     */
    function scheduleNextPoll() {
      if (stopped) {
        return;
      }

      nextPollTimer = setTimeout(
        () => void poll(),
        POLL_INTERVAL_MS
      );
    }

    /**
     * Handles frontend retrieval failures without
     * changing the authoritative proposal status.
     */
    function handlePollingFailure(
      error: unknown,
      timedOut: boolean
    ) {
      if (stopped) {
        return;
      }

      /*
       * An inaccessible application requires
       * explicit applicant intervention.
       */
      if (
        !timedOut &&
        error instanceof ApiError &&
        [401, 403, 404].includes(error.status)
      ) {
        setState({
          reference: currentReference,
          error:
            "Unable to access this application. " +
            "Please verify your application reference.",
          paused: true,
        });

        stop();
        return;
      }

      consecutiveFailures += 1;

      const shouldPause =
        consecutiveFailures >= MAX_CONSECUTIVE_FAILURES;

      let message: string;

      if (shouldPause) {
        message =
          "Unable to refresh your application. " +
          "Please try again.";
      } else if (timedOut) {
        message =
          "The status request timed out. " +
          "Attempting to refresh your application.";
      } else {
        message =
          "Connection interrupted. " +
          "Attempting to refresh your application.";
      }

      setState({
        reference: currentReference,
        error: message,
        paused: shouldPause,
      });

      if (shouldPause) {
        stop();
      } else {
        scheduleNextPoll();
      }
    }

    /**
     * Retrieves the latest persisted proposal view.
     */
    async function poll() {
      if (stopped) {
        return;
      }

      const controller = new AbortController();

      activeController = controller;

      let timedOut = false;

      requestTimeout = setTimeout(() => {
        timedOut = true;
        controller.abort();
      }, REQUEST_TIMEOUT_MS);

      try {
        const proposal = await resumeProposal(
          currentReference,
          controller.signal
        );

        /*
         * Cancellation caused by navigation,
         * withdrawal or effect cleanup must never
         * update the current applicant's state.
         */
        if (stopped) {
          return;
        }

        /*
         * Defend against an API implementation that
         * returns a response after the timeout.
         */
        if (timedOut) {
          handlePollingFailure(
            new Error("Status request timed out."),
            true
          );

          return;
        }

        if (controller.signal.aborted) {
          return;
        }

        consecutiveFailures = 0;

        setState({
          reference: currentReference,
          error: null,
          paused: false,
        });

        /*
         * Apply the complete authoritative response,
         * including underwriting and decision history.
         */
        onUpdate(proposal);

        /*
         * Stop polling once the backend reaches an
         * outcome that does not require polling.
         */
        if (!isUnderwritingInProgress(proposal.status)) {
          stop();
          return;
        }

        scheduleNextPoll();
      } catch (error: unknown) {
        /*
         * Intentional cancellation is not a
         * frontend retrieval failure.
         */
        if (stopped) {
          return;
        }

        handlePollingFailure(error, timedOut);
      } finally {
        clearTimeout(requestTimeout);

        if (activeController === controller) {
          activeController = null;
        }
      }
    }

    // The status screen has just fetched its detail view.
    scheduleNextPoll();

    return () => {
      stop();

      if (cancelRef.current === stop) {
        cancelRef.current = null;
      }
    };
  }, [
    reference,
    shouldPoll,
    generation,
    resumeProposal,
    onUpdate,
  ]);

  /*
   * Never display polling errors belonging to
   * another application reference or an inactive
   * underwriting workflow.
   */
  const showPollingState =
    shouldPoll && state.reference === reference;

  return {
    pollingError: showPollingState
      ? state.error
      : null,

    pollingPaused: showPollingState
      ? state.paused
      : false,

    cancel,

    retry,
  };
}
