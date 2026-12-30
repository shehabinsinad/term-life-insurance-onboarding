import type {
  ApplicantPolicyDetails,
  PolicySummary,
  AcceptInsuranceOfferRequest,
  WithdrawProposalRequest,
  ProposalFormData,
  CreateDraftResult,
  ProposalView,
  ProposalSummary,
  SubmissionResult,
} from "../types/proposal";



export class ApiError extends Error {
  readonly status: number;
  readonly code?: string;

  constructor(message: string, status: number, code?: string) {
    super(message);

    this.name = "ApiError";
    this.status = status;
    this.code = code;
  }
}

/**
 * Centralizes HTTP communication and error handling.
 *
 * Submission explicitly accepts HTTP 422 because it
 * contains a structured business validation outcome.
 */
async function request<T>(
  path: string,
  options: RequestInit = {},
  reference?: string,
  acceptedStatuses: readonly number[] = [],
  onUnauthorized?: () => void
): Promise<T> {
  const headers = new Headers(options.headers);

  if (options.body) {
    headers.set("Content-Type", "application/json");
  }

  if (reference) {
    headers.set("X-Application-Reference", reference);
  }

  const response = await fetch(path, {
    ...options,
    headers,
    cache: "no-store",
  });

  if (response.status === 401 && !options.signal?.aborted) onUnauthorized?.();
  options.signal?.throwIfAborted();

  if (
    !response.ok &&
    !acceptedStatuses.includes(response.status)
  ) {
    const error = await response.json().catch(() => null);

    throw new ApiError(
      error?.message ?? "Unable to process the request.",
      response.status,
      error?.code
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const result = await response.json() as T;
  options.signal?.throwIfAborted();
  return result;
}

export interface AuthSession {
  token: string;
  user: { id: string; fullName: string };
}

export function authenticate(mode: "login" | "register", details: { email: string; password: string; fullName?: string }) {
  return request<AuthSession>(`/api/auth/${mode}`, {
    method: "POST",
    body: JSON.stringify(details),
  });
}

export function proposalApi(token: string, sessionSignal: AbortSignal, onUnauthorized: () => void) {
  function authenticated<T>(
    path: string,
    options: RequestInit,
    reference?: string,
    acceptedStatuses?: readonly number[]
  ) {
    sessionSignal.throwIfAborted();
    return request<T>(`/api${path}`, {
      ...options,
      headers: { Authorization: `Bearer ${token}` },
      signal: options.signal ? AbortSignal.any([sessionSignal, options.signal]) : sessionSignal,
    }, reference, acceptedStatuses, onUnauthorized);
  }

  function createDraft(
    data: ProposalFormData
  ): Promise<CreateDraftResult> {
    return authenticated<CreateDraftResult>("/proposals/drafts", {
      method: "POST",
      body: JSON.stringify(data),
    });
  }

  function resumeProposal(
    reference: string,
    signal?: AbortSignal
  ): Promise<ProposalView> {
    return authenticated<ProposalView>(
      "/proposals/current",
      {
        method: "GET",
        signal,
      },
      reference
    );
  }

  function updateDraft(
    reference: string,
    data: ProposalFormData
  ): Promise<ProposalView> {
    return authenticated<ProposalView>(
      "/proposals/current/draft",
      {
        method: "PUT",
        body: JSON.stringify(data),
      },
      reference
    );
  }

  function withdrawProposal(
    reference: string,
    reason: WithdrawProposalRequest,
  ): Promise<ProposalView> {
    return authenticated<ProposalView>(
      "/proposals/current/withdrawal",
      { method: "POST", body: JSON.stringify(reason) },
      reference
    );
  }

  function submitProposal(
    data: ProposalFormData,
    reference: string | null
  ): Promise<SubmissionResult> {

    const path = reference
      ? "/proposals/current/submission"
      : "/proposals/submissions";

    return authenticated<SubmissionResult>(
      path,
      {
        method: "POST",
        body: JSON.stringify(data),
      },
      reference ?? undefined,
      [422]
    );
  }

  function reopenProposal(
    reference: string
  ): Promise<ProposalView> {
    return authenticated<ProposalView>(
      "/proposals/current/reopening",
      { method: "POST" },
      reference
    );
  }

  /**
   * Accepts the original persisted insurance offer.
   *
   * Successful acceptance atomically issues a policy.
   * Repeated successful requests return the existing
   * issued policy.
   */
  async function acceptInsuranceOffer(
    reference: string,
    confirmation: AcceptInsuranceOfferRequest
  ): Promise<ProposalView> {
    return authenticated<ProposalView>(
      "/proposals/current/offer/acceptance",
      {
        method: "POST",
        body: JSON.stringify(confirmation),
      },
      reference
    );
  }

  /**
   * Rejects the current insurance offer.
   *
   * Rejection closes the offer without issuing
   * an insurance policy.
   */
  async function rejectInsuranceOffer(
    reference: string
  ): Promise<ProposalView> {
    return authenticated<ProposalView>(
      "/proposals/current/offer/rejection",
      {
        method: "POST",
      },
      reference
    );
  }

  function listApplications(signal?: AbortSignal) {
    return authenticated<ProposalSummary[]>("/proposals", { method: "GET", signal });
  }

  function listPolicies(signal: AbortSignal) {
    return authenticated<PolicySummary[]>("/policies", { method: "GET", signal });
  }

  function getPolicy(number: string, signal: AbortSignal) {
    return authenticated<ApplicantPolicyDetails>(`/policies/${encodeURIComponent(number)}`, { method: "GET", signal });
  }

  return { listApplications, createDraft, resumeProposal, updateDraft, withdrawProposal, submitProposal,
    reopenProposal, acceptInsuranceOffer, rejectInsuranceOffer, listPolicies, getPolicy };
}
