import { useEffect, useState } from "react";
import { ApiError, type proposalApi } from "../api/proposalApi";
import type { ApplicantPolicyDetails, PolicySummary } from "../types/proposal";
import { formatCurrency, formatPaymentFrequency, formatPolicyDate, formatSumAssured } from "../utils/formatters";
import IssuedPolicySummary from "./insurance/IssuedPolicySummary";

interface MyPoliciesProps {
  api: ReturnType<typeof proposalApi>;
  onHome: () => void;
}

export default function MyPolicies({ api, onHome }: MyPoliciesProps) {
  const [policies, setPolicies] = useState<PolicySummary[] | null>(null);
  const [selected, setSelected] = useState<string | null>(null);
  const [details, setDetails] = useState<ApplicantPolicyDetails | null>(null);
  const [error, setError] = useState("");
  const [retry, setRetry] = useState(0);

  // Keep the list while viewing a contract. Leaving this screen discards both.
  useEffect(() => {
    if (selected === null && policies !== null) return;
    const request = new AbortController();

    async function load() {
      try {
        if (selected === null) {
          const result = await api.listPolicies(request.signal);
          if (!request.signal.aborted) setPolicies(result);
        } else {
          const result = await api.getPolicy(selected, request.signal);
          if (!request.signal.aborted) setDetails(result);
        }
      } catch (exception) {
        if (request.signal.aborted) return;
        if (exception instanceof ApiError && exception.status === 404 && selected !== null) {
          setError("This policy is unavailable. Return to My Policies to choose another policy.");
        } else {
          setError(selected ? "Unable to load this policy." : "Unable to load your policies.");
        }
      }
    }

    void load();
    return () => request.abort();
  }, [api, selected, policies, retry]);

  function selectPolicy(number: string | null) {
    setError("");
    setDetails(null);
    setSelected(number);
    window.scrollTo(0, 0);
  }

  return (
    <section aria-labelledby="policies-heading">
      <header className="home-heading">
        <h1 id="policies-heading">{selected ? "Policy details" : "My Policies"}</h1>
        {selected === null && <p>View your issued insurance policies and coverage details.</p>}
      </header>
      {selected && (
        <button type="button" className="secondary-button policy-back" onClick={() => selectPolicy(null)}>
          Back to My Policies
        </button>
      )}
      {error ? (
        <>
          <p role="alert" className="error-message">{error}</p>
          <button type="button" className="secondary-button" onClick={() => {
            setError("");
            setRetry(value => value + 1);
          }}>Try again</button>
        </>
      ) : selected ? (
        details ? (
          <IssuedPolicySummary policy={details.policy} policyholderName={details.policyholderName} />
        ) : <p role="status">Loading policy details…</p>
      ) : policies === null ? (
        <p role="status">Loading your policies…</p>
      ) : policies.length === 0 ? (
        <section className="entry-card">
          <h2>No issued policies yet</h2>
          <p>Once you accept an insurance offer and your policy is issued, it will appear here.</p>
          <button type="button" className="secondary-button" onClick={onHome}>Back to Home</button>
        </section>
      ) : (
        <ul className="policy-list">
          {policies.map(policy => (
            <li key={policy.policyNumber} className="entry-card">
              <span className="status-label" data-status="POLICY_ISSUED">Issued</span>
              <h2 id={policy.policyNumber}>{policy.policyNumber}</h2>
              <p>Term Life Insurance · {policy.policyTerm} years</p>
              <dl className="policy-detail-list">
                <div><dt>Sum assured</dt><dd>{formatSumAssured(policy.sumAssured)}</dd></div>
                <div><dt>Annual premium</dt><dd>{formatCurrency(policy.annualPremium)}</dd></div>
                <div><dt>Payment frequency</dt><dd>{formatPaymentFrequency(policy.paymentFrequency)}</dd></div>
                <div><dt>Commencement</dt><dd>{formatPolicyDate(policy.commencementDate)}</dd></div>
              </dl>
              <button type="button" className="secondary-button" aria-describedby={policy.policyNumber}
                onClick={() => selectPolicy(policy.policyNumber)}>
                View Policy
              </button>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
