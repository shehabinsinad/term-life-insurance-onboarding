import { isOpen, STATUS_LABELS } from "../applicationStatus";
import type { ProposalSummary } from "../types/proposal";

const dateFormat = new Intl.DateTimeFormat("en-IN", { dateStyle: "medium" });
const coverFormat = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" });

interface MyApplicationsProps {
  applications: ProposalSummary[] | null;
  error: string;
  busy: boolean;
  onRetry: () => void;
  onSelect: (reference: string) => Promise<void>;
}

export default function MyApplications({ applications, error, busy, onRetry, onSelect }: MyApplicationsProps) {
  return (
    <section aria-labelledby="applications-heading">
      <header className="home-heading">
        <h1 id="applications-heading">My Applications</h1>
        <p>Continue an open application or view a previous one.</p>
      </header>
      {error ? (
        <>
          <p className="error-message" role="alert">{error}</p>
          <button className="secondary-button" onClick={onRetry}>Try again</button>
        </>
      ) : applications === null ? (
        <p role="status">Loading your applications…</p>
      ) : applications.length === 0 ? (
        <p>You don’t have any saved applications yet.</p>
      ) : (
        <ul className="application-list">
          {applications.map((application) => (
            <li key={application.applicationReference} className="application-list-item">
              <div>
                <strong>{application.applicationReference}</strong>
                <p>Updated {dateFormat.format(new Date(application.updatedAt))}
                  {application.sumAssured != null && <> · Cover {coverFormat.format(application.sumAssured)}</>}
                </p>
              </div>
              <span className="status-label" data-status={application.status}>{STATUS_LABELS[application.status]}</span>
              <button type="button" className="secondary-button" disabled={busy}
                onClick={() => void onSelect(application.applicationReference)}>
                {isOpen(application.status) ? "Continue" : "View"}
              </button>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
