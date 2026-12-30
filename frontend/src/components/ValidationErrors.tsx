import type { ValidationError } from "../types/proposal";

import {
  FORM_STEPS,
  getValidationField,
} from "../validation/validationFields";

interface ValidationErrorsProps {
  errors: ValidationError[];
  onNavigate?: (step: number) => void;
  disabled?: boolean;
  previousAttempt?: boolean;
}

export default function ValidationErrors({
  errors,
  onNavigate,
  disabled = false,
  previousAttempt = false,
}: ValidationErrorsProps) {

  if (errors.length === 0) {
    return null;
  }

  const groupedErrors = new Map<
    number,
    ValidationError[]
  >();

  for (const error of errors) {

    const { step } = getValidationField(error.field);

    const existing = groupedErrors.get(step) ?? [];

    groupedErrors.set(step, [...existing, error]);
  }

  const groups = [...groupedErrors.entries()]
    .sort(([first], [second]) => first - second);

  return (
    <section
      className={previousAttempt ? "validation-errors previous-validation" : "validation-errors"}
      role="alert"
    >

      <h3>
        {previousAttempt
          ? "Issues from your previous submission"
          : "Please correct the following information"}
      </h3>

      <p>
        {errors.length} validation{" "}
        {errors.length === 1 ? "issue" : "issues"}{" "}
        across {groups.length}{" "}
        {groups.length === 1 ? "section" : "sections"}.
      </p>

      {previousAttempt && (
        <p>
          These issues were identified during your last
          submission. Your corrections will be assessed
          when you submit again.
        </p>
      )}

      {groups.map(([step, sectionErrors]) => (

        <div
          key={step}
          className="validation-section"
        >

          <div className="validation-section-header">

            <h4>{FORM_STEPS[step]}</h4>

            {onNavigate && (
              <button
                type="button"
                className="secondary-button"
                disabled={disabled}
                onClick={() => onNavigate(step)}
              >
                Go to section
              </button>
            )}

          </div>

          <ul>
            {sectionErrors.map((error, index) => (

              <li
                key={`${error.ruleCode}-${error.field}-${index}`}
              >

                <strong>
                  {getValidationField(error.field).label}:
                </strong>

                {" "}{error.message}

              </li>
            ))}
          </ul>

        </div>
      ))}

    </section>
  );
}