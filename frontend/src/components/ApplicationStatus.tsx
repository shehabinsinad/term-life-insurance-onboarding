import { STATUS_LABELS } from "../applicationStatus";
import type { ReactNode, RefObject } from "react";
import { isUnderwritingInProgress } from "../hooks/useUnderwritingPolling";
import type { AcceptInsuranceOfferRequest, ProposalStatus, ProposalView, ValidationError } from "../types/proposal";
import ApplicationHistory from "./ApplicationHistory";
import InsuranceOfferActions from "./insurance/InsuranceOfferActions";
import type { OfferResponseAction } from "./insurance/InsuranceOfferActions";
import IssuedPolicySummary from "./insurance/IssuedPolicySummary";
import UnderwritingResult from "./underwriting/UnderwritingResult";
import ValidationErrors from "./ValidationErrors";

interface ApplicationStatusProps {
  applicantName: string;
  hasReference: boolean;
  status: ProposalStatus | null;
  underwriting: ProposalView["underwriting"];
  policy: ProposalView["policy"] | null;
  history: ProposalView["history"];
  validationErrors: ValidationError[];
  busy: boolean;
  historyWarning: string;
  pollingError: string | null;
  pollingPaused: boolean;
  canRespondToOffer: boolean;
  activeOfferAction: OfferResponseAction | null;
  offerResponseUncertain: boolean;
  offerInteractionVersion: number;
  validationSection: RefObject<HTMLDivElement | null>;
  resultSection: RefObject<HTMLElement | null>;
  policySection: RefObject<HTMLDivElement | null>;
  onReopen: () => void;
  onRefresh: () => void;
  onAcceptOffer: (confirmation: AcceptInsuranceOfferRequest) => void;
  onRejectOffer: () => void;
  onMyPolicies: () => void;
  referenceCard: ReactNode;
  withdrawAction: ReactNode;
}

export default function ApplicationStatus({
  applicantName,
  hasReference,
  status,
  underwriting,
  policy,
  history,
  validationErrors,
  busy,
  historyWarning,
  pollingError,
  pollingPaused,
  canRespondToOffer,
  activeOfferAction,
  offerResponseUncertain,
  offerInteractionVersion,
  validationSection,
  resultSection,
  policySection,
  onReopen,
  onRefresh,
  onAcceptOffer,
  onRejectOffer,
  onMyPolicies,
  referenceCard,
  withdrawAction,
}: ApplicationStatusProps) {
  const processing = isUnderwritingInProgress(status);
  const canRefresh = hasReference && !(processing && pollingPaused);

  return (
    <div className="status-workspace">
      <div className="status-main">
        <div ref={validationSection}>
          <ValidationErrors errors={validationErrors} disabled={busy} />
        </div>

        <section className="application-card status-card" ref={resultSection}>
          <header className="status-heading">
            <div>
              <h1>Application status</h1>
              {applicantName && <p>Applicant: {applicantName}</p>}
            </div>
            {status && (
              <span className="status-label" data-status={status}>{STATUS_LABELS[status]}</span>
            )}
          </header>

          {status === "INVALID" && (
            <>
              <p>
                Your application contains information that
                does not meet our validation requirements.
                You can reopen it, correct the information
                and submit again.
              </p>

              <div className="form-actions">
                <button
                  type="button"
                  className="primary-button"
                  onClick={onReopen}
                  disabled={busy}
                >
                  {busy
                    ? "Reopening..."
                    : "Correct Application"}
                </button>
              </div>
            </>
          )}

          {underwriting && (
            <UnderwritingResult
              underwriting={underwriting}
              pollingPaused={pollingPaused}
            />
          )}

          {canRespondToOffer && (
            <InsuranceOfferActions
              key={offerInteractionVersion}
              disabled={busy || offerResponseUncertain}
              activeAction={activeOfferAction}
              onAccept={onAcceptOffer}
              onReject={onRejectOffer}
            />
          )}

          {offerResponseUncertain && (
            <div className="underwriting-refresh-error" role="alert">
              Your last request may have been processed. Refresh your application
              status before attempting another operation.
            </div>
          )}

          {status === "POLICY_ISSUED" && policy === null && (
            <div role="alert">
              <h3>Policy summary unavailable</h3>
              <p>Refresh your application status to retrieve your issued policy.</p>
            </div>
          )}

          {status === "OFFER_REJECTED" && (
            <p>You declined the insurance offer. Your application has been closed without issuing a policy.</p>
          )}

          {!underwriting && processing && (
            <section className="underwriting-progress" aria-live="polite">
              <div className="processing-heading">
                <span className="assessment-spinner" aria-hidden="true" />
                <h3>Retrieving your assessment status</h3>
              </div>
              <p>Your application has been submitted. We are retrieving its latest status.</p>
            </section>
          )}

          {!underwriting && (
            status === "ACCEPTED" ||
            status === "ACCEPTED_WITH_TERMS" ||
            status === "REFERRED_TO_UNDERWRITER" ||
            status === "PENDING"
          ) && (
            <section className="underwriting-refresh-error" role="status">
              <p>The latest underwriting details could not be displayed. Refresh your application status to retrieve them.</p>
            </section>
          )}

          {processing && pollingError && (
            <section className="underwriting-refresh-error" role="status">
              <p>{pollingError}</p>
              {pollingPaused && (
                <button type="button" className="secondary-button"
                  onClick={onRefresh} disabled={busy}>
                  Refresh assessment status
                </button>
              )}
            </section>
          )}

          {(canRefresh || withdrawAction) && (
            <div className="form-actions status-card-actions">
              {canRefresh && (
                <button
                  type="button"
                  className="secondary-button"
                  onClick={onRefresh}
                  disabled={busy}
                >
                  {busy
                    ? "Please wait..."
                    : "Refresh application status"}
                </button>
              )}
              {withdrawAction}
            </div>
          )}

          {status === "WITHDRAWN" && (
            <p>This application has been closed.</p>
          )}

          {status === "EXPIRED" && (
            <p>
              This draft has expired due to inactivity.
              You can start a new application.
            </p>
          )}
        </section>

        {policy !== null && (
          <div ref={policySection}>
            <IssuedPolicySummary key={policy.policyNumber} policy={policy} />
            <button type="button" className="secondary-button" disabled={busy} onClick={onMyPolicies}>
              My Policies
            </button>
          </div>
        )}

      </div>

      {hasReference && (
        <aside className="status-sidebar" aria-label="Application reference and history">
          {referenceCard}
          {historyWarning && <p className="field-hint" role="status">{historyWarning}</p>}
          <ApplicationHistory history={history} />
        </aside>
      )}
    </div>
  );
}
