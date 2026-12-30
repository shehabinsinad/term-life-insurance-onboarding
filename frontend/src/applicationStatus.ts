import type { ProposalStatus } from "./types/proposal";

export const STATUS_LABELS: Record<ProposalStatus, string> = {
  DRAFT: "Draft",
  SUBMITTED: "Submitted",
  INVALID: "Corrections needed",
  VALIDATED: "Awaiting assessment",
  UNDER_UNDERWRITING: "Assessment in progress",
  ACCEPTED: "Standard offer available",
  ACCEPTED_WITH_TERMS: "Conditional offer available",
  REFERRED_TO_UNDERWRITER: "Referred for review",
  PENDING: "Assessment pending",
  OFFER_ACCEPTED: "Offer accepted",
  OFFER_REJECTED: "Offer declined",
  POLICY_ISSUED: "Policy issued",
  WITHDRAWN: "Withdrawn",
  EXPIRED: "Expired",
};

export function isOpen(status: ProposalStatus): boolean {
  return !["POLICY_ISSUED", "OFFER_REJECTED", "WITHDRAWN", "EXPIRED"].includes(status);
}
