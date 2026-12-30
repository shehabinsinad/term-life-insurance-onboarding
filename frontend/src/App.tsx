import { isOpen } from "./applicationStatus";
import MyApplications from "./components/MyApplications";
import MyPolicies from "./components/MyPolicies";
import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";

import ApplicationStatus from "./components/ApplicationStatus";
import ProposalForm from "./components/form/ProposalForm";
import WithdrawalDialog from "./components/WithdrawalDialog";
import type { OfferResponseAction } from "./components/insurance/InsuranceOfferActions";
import { useUnderwritingPolling } from "./hooks/useUnderwritingPolling";

import { ApiError, proposalApi } from "./api/proposalApi";
import type { AuthSession } from "./api/proposalApi";
import AuthScreen from "./components/AuthScreen";
import PortalBrand from "./components/PortalBrand";

import {
  createEmptyProposal,
  toFormData,
} from "./types/proposal";

import type {
  ProposalFormData,
  ProposalSummary,
  ProposalView,
  ProposalStatus,
  CreateDraftResult,
  SubmissionResult,
  AcceptInsuranceOfferRequest,
  WithdrawProposalRequest,
  ValidationError,
} from "./types/proposal";

type Screen = "HOME" | "APPLICATIONS" | "POLICIES" | "FORM" | "STATUS";
type ScrollResult = "validation" | "form" | "status" | "policy";

interface ValidationFeedback {
  retainedErrors: ValidationError[] | null;
  previousAttempt: boolean;
}

const CURRENT_VALIDATION: ValidationFeedback = {
  retainedErrors: null,
  previousAttempt: false,
};

const WITHDRAWABLE_STATUSES: readonly ProposalStatus[] = [
  "DRAFT",
  "INVALID",
  "VALIDATED",
  "UNDER_UNDERWRITING",
  "PENDING",
  "ACCEPTED",
  "ACCEPTED_WITH_TERMS",
  "REFERRED_TO_UNDERWRITER",
];

const UNDERWRITING_RESULTS: readonly ProposalStatus[] = [
  "ACCEPTED", "ACCEPTED_WITH_TERMS", "REFERRED_TO_UNDERWRITER", "PENDING",
];

const AUTH_SESSION_KEY = "aster-life.auth-session";

function readAuthSession(): AuthSession | null {
  try {
    const stored = window.sessionStorage.getItem(AUTH_SESSION_KEY);
    const session: Partial<AuthSession> | null = stored ? JSON.parse(stored) : null;
    if (typeof session?.token === "string" && session.token &&
        typeof session.user?.id === "string" && typeof session.user.fullName === "string") {
      return { token: session.token, user: session.user };
    }
  } catch {
    // An unreadable or unavailable session falls back to sign-in.
  }
  return null;
}

function storeAuthSession(session: AuthSession | null) {
  try {
    if (session) {
      window.sessionStorage.setItem(AUTH_SESSION_KEY, JSON.stringify(session));
    } else {
      window.sessionStorage.removeItem(AUTH_SESSION_KEY);
    }
  } catch {
    // The current page can still sign in and out when storage is unavailable.
  }
}

function App() {
  const [session, setSession] = useState(readAuthSession);
  const [signInMessage, setSignInMessage] = useState("");

  function signIn(session: AuthSession) {
    storeAuthSession(session);
    setSignInMessage("");
    setSession(session);
  }

  const endSession = useCallback((message: string) => {
    storeAuthSession(null);
    setSignInMessage(message);
    setSession(null);
  }, []);

  return session
    ? <SignedInApp session={session} onEndSession={endSession} />
    : <AuthScreen onSignedIn={signIn} message={signInMessage} onClearMessage={() => setSignInMessage("")} />;
}

function SignedInApp({ session, onEndSession }: {
  session: AuthSession;
  onEndSession: (message: string) => void;
}) {
  const [controller] = useState(() => new AbortController());
  const [applications, setApplications] = useState<ProposalSummary[] | null>(null);
  const [listError, setListError] = useState("");
  const [listVersion, setListVersion] = useState(0);

  const endSession = useCallback((message: string) => {
    if (controller.signal.aborted) return;
    controller.abort();
    onEndSession(message);
  }, [controller, onEndSession]);

  const api = useMemo(() => proposalApi(session.token, controller.signal,
    () => endSession("Your session expired. Please sign in again.")), [session.token, controller, endSession]);

  useEffect(() => {
    const request = new AbortController();

    async function loadApplications() {
      try {
        const result = await api.listApplications(request.signal);
        if (!request.signal.aborted && !controller.signal.aborted) setApplications(result);
      } catch {
        if (!request.signal.aborted && !controller.signal.aborted) {
          setListError("Unable to load your applications. Please try again.");
        }
      }
    }

    void loadApplications();
    return () => request.abort();
  }, [api, controller, listVersion]);

  function reloadApplications() {
    if (controller.signal.aborted || (applications === null && !listError)) return;
    setApplications(null);
    setListError("");
    setListVersion((version) => version + 1);
  }

  return <ApplicantApp
    user={session.user}
    api={api}
    signal={controller.signal}
    applications={applications}
    listError={listError}
    reloadApplications={reloadApplications}
    logout={() => endSession("You have been logged out.")}
  />;
}

function ApplicantApp({ user, api, signal, applications, listError, reloadApplications, logout }: {
  user: AuthSession["user"];
  api: ReturnType<typeof proposalApi>;
  signal: AbortSignal;
  applications: ProposalSummary[] | null;
  listError: string;
  reloadApplications: () => void;
  logout: () => void;
}) {
  const { createDraft, resumeProposal, updateDraft, withdrawProposal, submitProposal,
    reopenProposal, acceptInsuranceOffer, rejectInsuranceOffer } = api;
  const [screen, setScreen] = useState<Screen>("HOME");

  const [formData, setFormData] = useState<ProposalFormData>(
    createEmptyProposal
  );

  const [reference, setReference] = useState<string | null>(
    null
  );

  const [accountConflict, setAccountConflict] = useState(false);
  const [proposal, setProposal] = useState<ProposalView | null>(null);
  const [receipt, setReceipt] = useState<CreateDraftResult | SubmissionResult | null>(null);
  const [validationFeedback, setValidationFeedback] = useState(CURRENT_VALIDATION);
  const [activeOfferAction, setActiveOfferAction] =
    useState<OfferResponseAction | null>(null);
  const [offerResponseUncertain, setOfferResponseUncertain] = useState(false);
  const [offerInteractionVersion, setOfferInteractionVersion] = useState(0);

  // Acquire synchronously before any asynchronous application operation.
  const operationInFlight = useRef(false);
  const listNeedsRefresh = useRef(false);
  const [busy, setBusy] = useState(false);
  const [isDirty, setIsDirty] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const [historyWarning, setHistoryWarning] = useState("");
  const [withdrawing, setWithdrawing] = useState(false);
  const scrollRequest = useRef<ScrollResult | null>(null);
  const displayedScreen = useRef<Screen | null>(null);
  const formSection = useRef<HTMLDivElement>(null);
  const validationSection = useRef<HTMLDivElement>(null);
  const resultSection = useRef<HTMLElement>(null);
  const policySection = useRef<HTMLDivElement>(null);

  const submission = receipt && "persisted" in receipt ? receipt : null;
  const persistedReceipt = receipt && (!submission || submission.persisted) ? receipt : null;
  const status = persistedReceipt?.status ?? proposal?.status ?? null;
  const underwriting = !persistedReceipt && status !== "POLICY_ISSUED"
    ? proposal?.underwriting ?? null
    : null;
  const policy = !persistedReceipt && status === "POLICY_ISSUED" ? proposal?.policy ?? null : null;
  const history = proposal?.history ?? [];
  const validationErrors = submission?.errors
    ?? validationFeedback.retainedErrors
    ?? proposal?.validationErrors
    ?? [];

  const applyProposalView = useCallback((result: ProposalView) => {
    setProposal(result);
    setReceipt(null);
    setValidationFeedback(CURRENT_VALIDATION);
    setFormData(toFormData(result));
    setHistoryWarning("");
  }, []);

  const applyPolledView = useCallback((result: ProposalView) => {
    if (UNDERWRITING_RESULTS.includes(result.status)) scrollRequest.current = "status";
    applyProposalView(result);
  }, [applyProposalView]);

  const {
    pollingError,
    pollingPaused,
    cancel: cancelPolling,
    retry: retryPolling,
  } = useUnderwritingPolling({
    reference,
    status,
    enabled: screen === "STATUS" && !busy,
    resumeProposal,
    onUpdate: applyPolledView,
  });

  useLayoutEffect(() => {
    const changedScreen = displayedScreen.current !== screen;
    displayedScreen.current = screen;

    const requested = scrollRequest.current;
    scrollRequest.current = null;

    // A newly rendered result takes priority over resetting the page.
    const target = requested === "validation"
      ? (screen === "FORM" ? formSection.current?.querySelector(".validation-errors") ?? formSection.current
        : validationSection.current)
      : requested === "form" ? formSection.current?.querySelector(".proposal-card")
        : requested === "policy" ? policySection.current
        : requested === "status" ? resultSection.current : null;
    if (target) {
      target.scrollIntoView({ block: "start" });
    } else if (changedScreen) {
      window.scrollTo(0, 0);
    }
  }, [proposal, receipt, screen]);

  useEffect(() => {
    if (!isDirty) return;
    function handleBeforeUnload(event: BeforeUnloadEvent) {
      event.preventDefault();
      event.returnValue = "";
    }
    window.addEventListener("beforeunload", handleBeforeUnload);
    return () => window.removeEventListener("beforeunload", handleBeforeUnload);
  }, [isDirty]);

  function handleFormChange(updatedData: ProposalFormData) {
    setFormData(updatedData);
    setIsDirty(true);
    if (validationErrors.length > 0 && !validationFeedback.previousAttempt) {
      setValidationFeedback({ ...validationFeedback, previousAttempt: true });
    }
  }

  function clearMessages() {
    setAccountConflict(false);
    setError("");
    setMessage("");
  }

  function handleError(exception: unknown) {
    if (signal.aborted) return;
    setAccountConflict(exception instanceof ApiError && exception.code === "ACCOUNT_OPEN_PROPOSAL");
    setError(
      exception instanceof Error
        ? exception.message
        : "Something went wrong. Please try again."
    );
  }

  function beginOperation(changesApplication = false): boolean {
    if (operationInFlight.current || busy) return false;
    operationInFlight.current = true;
    if (changesApplication) listNeedsRefresh.current = true;
    cancelPolling();
    setBusy(true);
    return true;
  }

  function endOperation(): void {
    operationInFlight.current = false;
    setBusy(false);
  }

  function resetOfferState(): void {
    setActiveOfferAction(null);
    setOfferResponseUncertain(false);
    setOfferInteractionVersion((version) => version + 1);
  }

  function resetSession(destination: "HOME" | "APPLICATIONS" | "POLICIES" | "FORM") {
    scrollRequest.current = null;
    setWithdrawing(false);
    retryPolling();
    clearMessages();
    setFormData(createEmptyProposal());
    setIsDirty(false);
    setReference(null);
    setProposal(null);
    setReceipt(null);
    setValidationFeedback(CURRENT_VALIDATION);
    setHistoryWarning("");
    resetOfferState();
    if (destination !== "FORM") {
      const selectedSummary = applications?.find((item) => item.applicationReference === reference);
      const selectionUnchanged = reference === null || (
        proposal !== null && selectedSummary?.status === proposal.status &&
        selectedSummary.updatedAt === proposal.updatedAt
      );
      if (applications === null || listNeedsRefresh.current || !selectionUnchanged) {
        reloadApplications();
      }
      listNeedsRefresh.current = false;
    }
    setScreen(destination);
  }

  function startApplication() {
    if (busy || operationInFlight.current) return;
    resetSession("FORM");
  }

  function leaveApplication(destination: "HOME" | "APPLICATIONS" | "POLICIES") {
    if (busy || operationInFlight.current) return;
    if (isDirty && !window.confirm("Leave this application? Unsaved changes will be lost.")) return;

    resetSession(destination);
  }

  async function handleSaveDraft() {
    if (!beginOperation(true)) return;
    clearMessages();

    try {
      // First save creates a proposal. Subsequent saves
      // update the same proposal using its reference.
      if (reference === null) {
        const result = await createDraft(formData);

        setReference(result.applicationReference);
        setReceipt(result);
        setValidationFeedback({
          retainedErrors: validationErrors.length > 0 ? validationErrors : null,
          previousAttempt: validationFeedback.previousAttempt,
        });

        setMessage("Draft saved successfully.");
      } else {
        const result = await updateDraft(reference, formData);

        applyProposalView(result);
        retainPreviousErrors(validationErrors);
        setMessage("Your draft has been updated successfully.");
      }
      setIsDirty(false);
    } catch (exception) {
      handleError(exception);
    } finally {
      endOperation();
    }
  }

  async function handleSubmit() {
    if (!beginOperation(true)) return;

    clearMessages();

    try {
      const result = await submitProposal(formData, reference);
      setValidationFeedback(CURRENT_VALIDATION);

      if (!result.persisted) {
        scrollRequest.current = "validation";
        setReceipt(result);
        setError(
          "Your application could not be submitted. " +
          "Please correct the information below."
        );
        return;
      }

      const submittedReference = result.applicationReference ?? reference;
      if (!submittedReference || !result.status) {
        throw new Error("An incomplete submission response was received.");
      }

      // Preserve the committed submission before attempting a follow-up read.
      if (result.status === "INVALID") scrollRequest.current = "validation";
      setReference(submittedReference);
      setReceipt(result);
      resetOfferState();
      setIsDirty(false);
      setScreen("STATUS");

      setMessage(result.status === "INVALID"
        ? "Your application has been recorded. Please correct the validation issues and resubmit."
        : "Your application has been submitted successfully.");

      try {
        const current = await resumeProposal(submittedReference);
        if (UNDERWRITING_RESULTS.includes(current.status)) scrollRequest.current = "status";
        applyProposalView(current);
      } catch {
        // A failed read does not undo a committed submission.
        setHistoryWarning(
          "Your application was recorded, but its latest details could not be retrieved. Refresh the application status."
        );
      }
    } catch (exception) {
      handleError(exception);
    } finally {
      endOperation();
    }
  }

  async function handleRefreshStatus() {
    if (!reference || !beginOperation()) return;
    clearMessages();
    try {
      const current = await resumeProposal(reference);
      applyProposalView(current);
      setOfferResponseUncertain(false);
      setOfferInteractionVersion((version) => version + 1);
      setScreen(current.status === "DRAFT" ? "FORM" : "STATUS");
    } catch {
      setHistoryWarning("Unable to refresh your application. Please try again.");
    } finally {
      retryPolling();
      endOperation();
    }
  }

  async function handleResume(selectedReference: string) {
    if (!beginOperation()) return;
    clearMessages();

    try {
      const result = await resumeProposal(selectedReference);
      if (signal.aborted) return;
      setIsDirty(false);
      setReference(selectedReference);
      resetOfferState();
      applyProposalView(result);
      setScreen(result.status === "DRAFT" ? "FORM" : "STATUS");
    } catch (exception) {
      handleError(exception);
    } finally {
      endOperation();
    }
  }

  async function handleWithdraw(reason: WithdrawProposalRequest) {
    if (!reference || busy || operationInFlight.current || offerResponseUncertain ||
        status === null || !WITHDRAWABLE_STATUSES.includes(status)) {
      return;
    }

    if (!beginOperation(true)) return;
    clearMessages();

    try {
      const result = await withdrawProposal(reference, reason);

      scrollRequest.current = "status";
      applyProposalView(result);
      setScreen("STATUS");
      setIsDirty(false);
      setMessage("Your application has been withdrawn.");
    } catch (exception) {
      handleError(exception);
      retryPolling();
    } finally {
      setWithdrawing(false);
      endOperation();
    }
  }

  function retainPreviousErrors(errors: ValidationError[]) {
    if (errors.length > 0) {
      setValidationFeedback({ retainedErrors: errors, previousAttempt: true });
    }
  }

  async function handleReopen() {
    if (!reference || status !== "INVALID" || !beginOperation(true)) return;
    clearMessages();
    try {
      const result = await reopenProposal(reference);
      scrollRequest.current = "form";
      applyProposalView(result);
      retainPreviousErrors(validationErrors);
      setIsDirty(false);
      setScreen("FORM");
      setMessage(
        "Your application has been reopened. " +
        "Correct the information and submit again."
      );
    } catch (exception) {
      handleError(exception);
    } finally {
      endOperation();
    }
  }

  const canRespondToOffer =
    (status === "ACCEPTED" || status === "ACCEPTED_WITH_TERMS") &&
    underwriting?.offer?.status === "OPEN";

  async function handleOfferResponse(
    action: OfferResponseAction,
    confirmation?: AcceptInsuranceOfferRequest
  ): Promise<void> {
    if (!reference || !canRespondToOffer || offerResponseUncertain) return;
    if (action === "ACCEPT" && confirmation?.termsAccepted !== true) return;
    if (!beginOperation(true)) return;

    clearMessages();
    setActiveOfferAction(action);
    const expectedStatus = action === "ACCEPT" ? "POLICY_ISSUED" : "OFFER_REJECTED";

    try {
      const result = action === "ACCEPT"
        ? await acceptInsuranceOffer(reference, { termsAccepted: true })
        : await rejectInsuranceOffer(reference);
      if (result.status !== expectedStatus ||
          (expectedStatus === "POLICY_ISSUED" && !result.policy)) {
        throw new Error("Incomplete offer response");
      }
      scrollRequest.current = action === "ACCEPT" ? "policy" : "status";
      applyProposalView(result);
      setIsDirty(false);
      setOfferResponseUncertain(false);
    } catch {
      // A lost response may follow a committed mutation. Never retry POST automatically.
      setOfferResponseUncertain(true);
      try {
        const current = await resumeProposal(reference);
        if (current.status === "POLICY_ISSUED" || current.status === "OFFER_REJECTED" ||
            current.status === "WITHDRAWN") {
          scrollRequest.current = current.status === "POLICY_ISSUED" ? "policy" : "status";
        }
        applyProposalView(current);
        setIsDirty(false);
        setScreen(current.status === "DRAFT" ? "FORM" : "STATUS");
        setOfferResponseUncertain(false);
        if (current.status !== expectedStatus) {
          setError("Your requested operation could not be confirmed. Review the latest application status before trying again.");
        }
      } catch {
        setError("The outcome of your request could not be confirmed. Refresh your application before attempting another action.");
      }
    } finally {
      setOfferInteractionVersion((version) => version + 1);
      setActiveOfferAction(null);
      endOperation();
    }
  }

  function handleAcceptInsuranceOffer(confirmation: AcceptInsuranceOfferRequest): void {
    void handleOfferResponse("ACCEPT", confirmation);
  }

  function handleRejectInsuranceOffer(): void {
    void handleOfferResponse("REJECT");
  }

  const canWithdraw =
    status !== null &&
    WITHDRAWABLE_STATUSES.includes(status);

  const openApplication = applications?.find((application) => isOpen(application.status));
  const referenceCard = reference && (
    <section className="reference-card">
      <strong>Application number</strong>
      <code>{reference}</code>
    </section>
  );

  const withdrawAction = reference && canWithdraw && (
    <button
      type="button"
      className="danger-button"
      onClick={() => setWithdrawing(true)}
      disabled={busy || offerResponseUncertain}
    >
      Withdraw Application
    </button>
  );

  return (
    <main className={screen === "HOME" ? "portal-shell portal-home" : "portal-shell"}>
      <header className="site-header portal-header">
        <PortalBrand />
        <div className="portal-account">
          <span className="account-avatar" aria-hidden="true">{Array.from(user.fullName)[0]?.toUpperCase()}</span>
          <span className="account-name">{user.fullName}</span>
          {screen !== "HOME" && (
            <button className="secondary-button" onClick={() => leaveApplication("HOME")} disabled={busy}>
              Home
            </button>
          )}
          {screen === "HOME" && (
            <button className="secondary-button logout-button" onClick={logout}>Logout</button>
          )}
        </div>
      </header>

      {error && (
        <div className="error-message" role="alert">
          {error}
          {accountConflict && (
            <p><button className="secondary-button" type="button" disabled={busy}
              onClick={() => leaveApplication("APPLICATIONS")}>Go to My Applications</button></p>
          )}
        </div>
      )}

      {message && (
        <div className={status === "INVALID" ? "error-message" : "success-message"} role="status">
          {message}
        </div>
      )}

      {screen === "HOME" && (
        <>
          <header className="home-heading">
            <h1>Welcome, {user.fullName.trim().split(/\s+/)[0]}.</h1>
            <p>Term Life Insurance — New Business Onboarding</p>
          </header>

          <div className="entry-options" aria-label="Application options">
            <section className="entry-card entry-card-primary">
              <span className="entry-icon" aria-hidden="true">+</span>
              <h2>{openApplication ? "Continue your application" : "Apply for cover"}</h2>
              {listError ? (
                <>
                  <p role="alert">{listError}</p>
                  <button className="secondary-button" onClick={reloadApplications}>Try again</button>
                </>
              ) : applications === null ? (
                <p role="status">Checking your applications?</p>
              ) : (
                <>
                  <p>{openApplication ? "Resume your draft or check its latest status." : "Enter the applicant's details, choose cover and complete the health declarations."}</p>
                  <button className="primary-button" disabled={busy}
                    onClick={() => openApplication ? void handleResume(openApplication.applicationReference) : startApplication()}>
                    {openApplication ? "Continue Application" : "Start Application"} <span aria-hidden="true">?</span>
                  </button>
                </>
              )}
            </section>
            <section className="entry-card">
              <span className="entry-icon" aria-hidden="true">↪</span>
              <h2>My Applications</h2>
              <p>View your application history, decisions and offers.</p>
              <button className="secondary-button" disabled={busy}
                onClick={() => leaveApplication("APPLICATIONS")}>
                My Applications <span aria-hidden="true">?</span>
              </button>
            </section>
            <section className="entry-card">
              <span className="entry-icon" aria-hidden="true">✓</span>
              <h2>My Policies</h2>
              <p>Review your issued policies, cover and premium schedules.</p>
              <button className="secondary-button" disabled={busy} onClick={() => leaveApplication("POLICIES")}>
                My Policies <span aria-hidden="true">→</span>
              </button>
            </section>
          </div>

        </>
      )}

      {screen === "POLICIES" && (
        <MyPolicies api={api} onHome={() => leaveApplication("HOME")} />
      )}

      {screen === "APPLICATIONS" && (
        <MyApplications applications={applications} error={listError} busy={busy}
          onRetry={reloadApplications} onSelect={handleResume} />
      )}

      {screen === "FORM" && (
        <div ref={formSection}>
          <ProposalForm
            data={formData}
            onChange={handleFormChange}
            onSaveDraft={handleSaveDraft}
            onSubmit={handleSubmit}
            busy={busy}
            reference={reference}
            withdrawAction={withdrawAction}
            validationErrors={validationErrors}
            previousAttempt={validationFeedback.previousAttempt}
          />
        </div>
      )}

      {screen === "STATUS" && (
        <ApplicationStatus
          applicantName={formData.fullName}
          hasReference={reference !== null}
          status={status}
          underwriting={underwriting}
          policy={policy}
          history={history}
          validationErrors={validationErrors}
          busy={busy}
          historyWarning={historyWarning}
          pollingError={pollingError}
          pollingPaused={pollingPaused}
          canRespondToOffer={canRespondToOffer}
          activeOfferAction={activeOfferAction}
          offerResponseUncertain={offerResponseUncertain}
          offerInteractionVersion={offerInteractionVersion}
          validationSection={validationSection}
          resultSection={resultSection}
          policySection={policySection}
          onReopen={handleReopen}
          onRefresh={handleRefreshStatus}
          onAcceptOffer={handleAcceptInsuranceOffer}
          onRejectOffer={handleRejectInsuranceOffer}
          onMyPolicies={() => leaveApplication("POLICIES")}
          referenceCard={referenceCard}
          withdrawAction={withdrawAction}
        />
      )}

      {withdrawAction && withdrawing && (
        <WithdrawalDialog
          openOffer={canRespondToOffer}
          busy={busy}
          onCancel={() => setWithdrawing(false)}
          onConfirm={handleWithdraw}
        />
      )}
    </main>
  );
}

export default App;
