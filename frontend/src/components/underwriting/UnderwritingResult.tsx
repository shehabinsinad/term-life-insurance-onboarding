import type {
  ApplicantUnderwritingView,
} from "../../types/proposal";

import InsuranceOfferSummary from "../insurance/InsuranceOfferSummary";

import RiskExplanation from "./RiskExplanation";

interface UnderwritingResultProps {
  underwriting: ApplicantUnderwritingView;
  pollingPaused?: boolean;
}

/**
 * Renders the authoritative applicant-facing
 * underwriting outcome.
 *
 * This component does not perform underwriting,
 * derive risk bands or calculate insurance terms.
 */
function UnderwritingResult({
  underwriting,
  pollingPaused = false,
}: UnderwritingResultProps) {
  switch (underwriting.outcome) {
    case "AWAITING_ASSESSMENT":
      return (
        <section
          className="underwriting-progress"
          aria-label="Awaiting assessment"
          aria-live="polite"
        >
          <h3>Awaiting underwriting assessment</h3>

          <p>{underwriting.message}</p>

          <p className="offer-note">
            {pollingPaused
                ? "Automatic status refresh is paused. Use the refresh action to retrieve the latest status."
                : "Your application status will refresh automatically."}
          </p>
        </section>
      );

    case "ASSESSMENT_IN_PROGRESS":
      return (
        <section
          className="underwriting-progress"
          aria-label="Assessment in progress"
          aria-live="polite"
        >
          <div className="processing-heading">
            {!pollingPaused && (
            <span
                className="assessment-spinner"
                aria-hidden="true"
            />
            )}

            <h3>Your application is being assessed</h3>
          </div>

          <p>{underwriting.message}</p>

          <p className="offer-note">
            {pollingPaused
                ? "Automatic status refresh is paused. Your assessment may still be progressing."
                : "We are retrieving the latest assessment status automatically."}
          </p>
        </section>
      );

    case "ACCEPTED":
    case "ACCEPTED_WITH_TERMS": {
      const conditional =
        underwriting.outcome ===
        "ACCEPTED_WITH_TERMS";

      return (
        <div className="underwriting-result">
          <section
            className={
              conditional
                ? "underwriting-banner outcome-conditional"
                : "underwriting-banner outcome-accepted"
            }
            aria-live="polite"
          >
            <h3>
              {conditional
                ? "Accepted with additional terms"
                : "Application accepted"}
            </h3>

            <p>{underwriting.message}</p>

            {conditional && (
              <p>
                Review the premium loading and any
                additional coverage exclusions
                specified in your offer.
              </p>
            )}
          </section>

          <InsuranceOfferSummary
            offer={underwriting.offer}
          />

          <RiskExplanation
            riskBand={underwriting.riskBand}
            riskFactors={underwriting.riskFactors}
          />
        </div>
      );
    }

    case "REFERRED_TO_UNDERWRITER":
      return (
        <section
          className="underwriting-banner outcome-referred"
          aria-live="polite"
        >
          <h3>Further underwriting review required</h3>

          <p>{underwriting.message}</p>

          <p>
            An insurance offer is not currently
            available.
          </p>

        </section>
      );

    case "PENDING":
      return (
        <section
          className="underwriting-banner outcome-pending"
          aria-live="polite"
        >
          <h3>Assessment pending</h3>

          <p>{underwriting.message}</p>

        </section>
      );
  }
}

export default UnderwritingResult;