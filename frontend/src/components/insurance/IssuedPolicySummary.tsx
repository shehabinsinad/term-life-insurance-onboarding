import { useState } from "react";

import type {
  ApplicantPolicyView,
} from "../../types/proposal";

import {
  formatCurrency,
  formatPaymentFrequency,
  formatPolicyDate,
  formatPolicyTimestamp,
} from "../../utils/formatters";
import PremiumAmounts from "./PremiumAmounts";

interface IssuedPolicySummaryProps {
  policy: ApplicantPolicyView;
  policyholderName?: string;
}

type CopyStatus =
  | "IDLE"
  | "COPIED"
  | "FAILED";

const coverageFormatter =
  new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    minimumFractionDigits: 0,
    maximumFractionDigits: 2,
  });

/**
 * Displays the immutable policy summary
 * returned by the backend.
 *
 * Contractual values must not be recalculated
 * or inferred from current underwriting rules.
 */
export default function IssuedPolicySummary({
  policy,
  policyholderName,
}: IssuedPolicySummaryProps) {
  const [copyStatus, setCopyStatus] =
    useState<CopyStatus>("IDLE");

  const premium = policy.premium;

  const schedule = premium.paymentSchedule;

  const frequencyLabel = formatPaymentFrequency(schedule.frequency);

  async function handleCopyPolicyNumber(): Promise<void> {
    try {
      await navigator.clipboard.writeText(
        policy.policyNumber
      );

      setCopyStatus("COPIED");
    } catch {
      setCopyStatus("FAILED");
    }
  }

  return (
    <section
      className="application-card issued-policy"
      aria-label="Issued insurance policy"
    >
      {!policyholderName && <header className="issued-policy-header">
        <span
          className="issued-policy-success-icon"
          aria-hidden="true"
        >
          ✓
        </span>

        <h2>Policy successfully issued</h2>

        <p>
          Your insurance offer has been accepted
          and your prototype term life policy
          has been issued.
        </p>
      </header>}

      <div className="policy-number-panel">
        <div className="policy-number-information">
          <span className="policy-label">
            Policy number
          </span>

          <strong className="policy-number">
            {policy.policyNumber}
          </strong>
        </div>

        <button
          type="button"
          className="policy-copy-button"
          onClick={handleCopyPolicyNumber}
          aria-label="Copy policy number"
        >
          {copyStatus === "COPIED"
            ? "Copied"
            : "Copy"}
        </button>
      </div>

      <div
        className="policy-copy-feedback"
        role="status"
        aria-live="polite"
      >
        {copyStatus === "COPIED" &&
          "Policy number copied to clipboard."}

        {copyStatus === "FAILED" &&
          "Unable to copy automatically. You can select and copy the policy number manually."}
      </div>

      <div className="policy-highlights">
        <div className="policy-highlight">
          <span className="policy-label">
            Life cover
          </span>

          <strong>
            {coverageFormatter.format(
              policy.sumAssured
            )}
          </strong>
        </div>

        <div className="policy-highlight">
          <span className="policy-label">
            {frequencyLabel} installment
          </span>

          <strong>
            {formatCurrency(
              schedule.regularInstallment
            )}
          </strong>
        </div>
      </div>

      <section className="policy-summary-section">
        <h3>Policy details</h3>

        <dl className="policy-detail-list">
          {policyholderName && (
            <div>
              <dt>Policyholder</dt>
              <dd>{policyholderName}</dd>
            </div>
          )}
          <div>
            <dt>Insurance product</dt>
            <dd>Term Life Insurance</dd>
          </div>

          <div>
            <dt>Policy term</dt>
            <dd>{policy.policyTerm} years</dd>
          </div>

          <div>
            <dt>Entry age</dt>
            <dd>{policy.entryAge} years</dd>
          </div>

          <div>
            <dt>Commencement date</dt>
            <dd>
              {formatPolicyDate(
                policy.commencementDate
              )}
            </dd>
          </div>

          <div>
            <dt>Maturity date</dt>
            <dd>
              {formatPolicyDate(
                policy.maturityDate
              )}
            </dd>
          </div>

          <div>
            <dt>Issued on</dt>
            <dd>
              {formatPolicyTimestamp(
                policy.issuedAt
              )}
            </dd>
          </div>
        </dl>
      </section>

      <section className="policy-summary-section">
        <h3>Premium breakdown</h3>

        <dl className="policy-detail-list">
          <PremiumAmounts
            premium={premium}
            loadingLabel="Loading amount"
            totalLabel="Final annual premium"
            totalClassName="policy-premium-total"
          />
        </dl>
      </section>

      <section className="policy-summary-section">
        <h3>Payment schedule</h3>

        <dl className="policy-detail-list">
          <div>
            <dt>Payment frequency</dt>

            <dd>{frequencyLabel}</dd>
          </div>

          <div>
            <dt>Installments per year</dt>

            <dd>
              {schedule.installmentsPerYear}
            </dd>
          </div>

          <div>
            <dt>Regular installment</dt>

            <dd>
              {formatCurrency(
                schedule.regularInstallment
              )}
            </dd>
          </div>

          <div>
            <dt>Final installment</dt>

            <dd>
              {formatCurrency(
                schedule.finalInstallment
              )}
            </dd>
          </div>
        </dl>

        {schedule.regularInstallment !==
          schedule.finalInstallment && (
          <p className="policy-installment-note">
            The final installment differs slightly
            to preserve the exact annual premium
            after rounding.
          </p>
        )}

        <p className="policy-installment-note">
          The payment schedule represents the
          accepted policy terms. No payment has
          been collected through this application.
        </p>
      </section>

      <section className="policy-summary-section">
        <h3>Additional coverage exclusions</h3>

        {policy.exclusions.length === 0 ? (
          <p className="policy-no-exclusions">
            No additional underwriting exclusions
            were applied to this policy.
          </p>
        ) : (
          <>
            <p className="policy-exclusions-introduction">
              The following additional exclusions
              form part of your accepted policy
              terms.
            </p>

            <ul className="policy-exclusions">
              {policy.exclusions.map(
                (exclusion) => (
                  <li key={exclusion.code}>
                    <strong>
                      {exclusion.label}
                    </strong>

                    <p>
                      {exclusion.description}
                    </p>
                  </li>
                )
              )}
            </ul>
          </>
        )}
      </section>
    </section>
  );
}
