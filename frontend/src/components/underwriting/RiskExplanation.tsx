import type {
  ApplicantRiskBand,
  ApplicantRiskFactorView,
} from "../../types/proposal";

interface RiskExplanationProps {
  riskBand: ApplicantRiskBand;
  riskFactors: ApplicantRiskFactorView[];
}

/**
 * Displays applicant-approved model explanations.
 *
 * Raw predictions, numerical contributions and
 * internal model evidence are not available here.
 */
function RiskExplanation({
  riskBand,
  riskFactors,
}: RiskExplanationProps) {
  const riskLabel =
    riskBand === "LOW" ? "Low" : "Medium";

  return (
    <section
      className="risk-explanation"
      aria-label="Underwriting risk explanation"
    >
      <h3>Understanding your assessment</h3>

      <div className="risk-category">
        <span>Estimated risk category</span>

        <strong
          className={
            riskBand === "LOW"
              ? "risk-band risk-band-low"
              : "risk-band risk-band-medium"
          }
        >
          {riskLabel}
        </strong>
      </div>

      <h4>Factors influencing your assessment</h4>

      {riskFactors.length === 0 ? (
        <p className="offer-note">
          No individual risk factor explanations
          are available for this assessment.
        </p>
      ) : (
        <ul className="risk-factor-list">
          {riskFactors.map((factor) => {
            const increasesRisk =
              factor.direction ===
              "INCREASES_ESTIMATED_RISK";

            return (
              <li key={factor.label}>
                <div className="risk-factor-heading">
                  <strong>{factor.label}</strong>

                  <span
                    className={
                      increasesRisk
                        ? "factor-direction factor-increase"
                        : "factor-direction factor-decrease"
                    }
                  >
                    {increasesRisk
                      ? "Higher estimated risk"
                      : "Lower estimated risk"}
                  </span>
                </div>

                <p>{factor.description}</p>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}

export default RiskExplanation;