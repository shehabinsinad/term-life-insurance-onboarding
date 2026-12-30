import type { ProposalFormData } from "../../../types/proposal";

interface DeclarationProps {
  consent: ProposalFormData["consentDeclaration"];
  onChange: (changes: Partial<ProposalFormData["consentDeclaration"]>) => void;
  fieldError: (field: string) => string | undefined;
}

export default function Declaration({
  consent,
  fieldError,
  onChange,
}: DeclarationProps) {
  const informationError = fieldError("informationIsTrue");
  const assessmentError = fieldError("automatedAssessmentConsent");

  return (
    <>
      <div className="consent-field">
        <label className="declaration-field">
          <input
            type="checkbox"
            aria-required={true}
            aria-invalid={Boolean(informationError)}
            aria-describedby={informationError ? "informationIsTrue-error" : undefined}
            checked={consent.informationIsTrue === true}
            onChange={(event) =>
              onChange({
                informationIsTrue: event.target.checked,
              })
            }
          />

          <span>
            I confirm that the information provided is
            true and complete to the best of my knowledge.
            <span className="required"> *</span>
          </span>
        </label>
        {informationError && (
          <small id="informationIsTrue-error" className="field-error">{informationError}</small>
        )}
      </div>

      <div className="consent-field">
        <label className="declaration-field">
          <input
            type="checkbox"
            aria-required={true}
            aria-invalid={Boolean(assessmentError)}
            aria-describedby={assessmentError ? "automatedAssessmentConsent-error" : undefined}
            checked={
              consent.automatedAssessmentConsent === true
            }
            onChange={(event) =>
              onChange({
                automatedAssessmentConsent:
                  event.target.checked,
              })
            }
          />

          <span>
            I consent to automated assessment of my
            insurance application.
            <span className="required"> *</span>
          </span>
        </label>
        {assessmentError && (
          <small id="automatedAssessmentConsent-error" className="field-error">{assessmentError}</small>
        )}
      </div>
    </>
  );
}
