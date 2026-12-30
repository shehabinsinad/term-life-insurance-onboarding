import { useState } from "react";

import type {
  AcceptInsuranceOfferRequest,
} from "../../types/proposal";

export type OfferResponseAction =
  | "ACCEPT"
  | "REJECT";

interface InsuranceOfferActionsProps {
  /**
   * Disables offer actions while another application
   * operation is in progress.
   */
  disabled?: boolean;

  /**
   * Identifies the active offer response operation.
   *
   * The parent owns the authoritative request state.
   */
  activeAction: OfferResponseAction | null;

  /**
   * Called only after explicit applicant consent.
   */
  onAccept: (
    confirmation: AcceptInsuranceOfferRequest
  ) => void;

  /**
   * Called only after rejection is confirmed.
   */
  onReject: () => void;
}

/**
 * Presents applicant controls for responding to an
 * existing OPEN insurance offer.
 *
 * This component manages interaction state only.
 * API communication and lifecycle changes belong
 * to the parent application component.
 */
export default function InsuranceOfferActions({
  disabled = false,
  activeAction,
  onAccept,
  onReject,
}: InsuranceOfferActionsProps) {
  const [termsAccepted, setTermsAccepted] =
    useState(false);

  const [
    confirmingRejection,
    setConfirmingRejection,
  ] = useState(false);

  const isAccepting =
    activeAction === "ACCEPT";

  const isRejecting =
    activeAction === "REJECT";

  const isBusy =
    disabled || activeAction !== null;

  function handleAccept(): void {
    if (
      isBusy ||
      !termsAccepted ||
      confirmingRejection
    ) {
      return;
    }

    onAccept({
      termsAccepted: true,
    });
  }

  function beginRejection(): void {
    if (isBusy) {
      return;
    }

    /*
     * Clear previous consent when the applicant
     * changes their intended response.
     */
    setTermsAccepted(false);

    setConfirmingRejection(true);
  }

  function cancelRejection(): void {
    if (isBusy) {
      return;
    }

    setConfirmingRejection(false);
  }

  function confirmRejection(): void {
    if (
      isBusy ||
      !confirmingRejection
    ) {
      return;
    }

    onReject();
  }

  return (
    <section
      className="offer-response"
      aria-label="Respond to insurance offer"
      aria-busy={activeAction !== null}
    >
      <h3>Respond to your offer</h3>

      <p className="offer-response-introduction">
        Review the offered coverage, premium,
        payment schedule and any applicable
        exclusions before making your decision.
      </p>

      {confirmingRejection ? (
        <div
          className="offer-rejection-confirmation"
          role="group"
          aria-label="Confirm offer rejection"
        >
          <h4>Reject this insurance offer?</h4>

          <p>
            Rejecting this offer will close your
            application without issuing a policy.
            This decision cannot be reversed.
          </p>

          <div className="offer-response-buttons">
            <button
              type="button"
              className="offer-danger-button"
              disabled={isBusy}
              onClick={confirmRejection}
            >
              {isRejecting
                ? "Rejecting offer..."
                : "Confirm rejection"}
            </button>

            <button
              type="button"
              className="offer-secondary-button"
              disabled={isBusy}
              onClick={cancelRejection}
            >
              Cancel
            </button>
          </div>
        </div>
      ) : (
        <>
          <label className="offer-consent">
            <input
              type="checkbox"
              checked={termsAccepted}
              disabled={isBusy}
              onChange={(event) =>
                setTermsAccepted(
                  event.target.checked
                )
              }
            />

            <span>
              I have reviewed and agree to the
              offered coverage, premium, payment
              schedule and applicable exclusions.
            </span>
          </label>

          {!termsAccepted && !isBusy && (
            <p className="field-hint">
              Explicit confirmation is required
              before accepting the offer.
            </p>
          )}

          <div className="offer-response-buttons">
            <button
              type="button"
              className="offer-accept-button"
              disabled={
                isBusy || !termsAccepted
              }
              onClick={handleAccept}
            >
              {isAccepting
                ? "Issuing policy..."
                : "Accept offer and issue policy"}
            </button>

            <button
              type="button"
              className="offer-secondary-button"
              disabled={isBusy}
              onClick={beginRejection}
            >
              Reject offer
            </button>
          </div>
        </>
      )}

      {activeAction !== null && (
        <p
          className="offer-response-progress"
          role="status"
          aria-live="polite"
        >
          {isAccepting
            ? "Your acceptance is being processed."
            : "Your rejection is being processed."}
        </p>
      )}
    </section>
  );
}