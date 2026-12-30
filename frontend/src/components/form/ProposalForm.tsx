import { useLayoutEffect, useRef, useState } from "react";
import type { ReactNode } from "react";
import type { ProposalFormData, ValidationError } from "../../types/proposal";
import { getContactErrors, validateContactField } from "../../validation/contactValidation";
import type { ContactField } from "../../validation/contactValidation";
import {
  getRelevantBackendErrors,
  validateAllSections,
  validateSection,
} from "../../validation/sectionValidation";
import { FORM_STEPS, getValidationField } from "../../validation/validationFields";
import ValidationErrors from "../ValidationErrors";
import ApplicantIdentification from "./sections/ApplicantIdentification";
import PersonalDetails from "./sections/PersonalDetails";
import CoverDetails from "./sections/CoverDetails";
import HealthDetails from "./sections/HealthDetails";
import SeriousMedicalDeclarations from "./sections/SeriousMedicalDeclarations";
import LifestyleDetails from "./sections/LifestyleDetails";
import Declaration from "./sections/Declaration";
import ReviewAndSubmit from "./sections/ReviewAndSubmit";

type MoneyField = "annualIncome" | "sumAssured" | "existingLifeCover";

interface ProposalFormProps {
  data: ProposalFormData;
  onChange: (data: ProposalFormData) => void;
  onSaveDraft: () => Promise<void>;
  onSubmit: () => Promise<void>;
  busy: boolean;
  reference: string | null;
  withdrawAction: ReactNode;
  validationErrors: ValidationError[];
  previousAttempt: boolean;
}

export default function ProposalForm({
  data,
  onChange,
  onSaveDraft,
  onSubmit,
  busy,
  reference,
  withdrawAction,
  validationErrors,
  previousAttempt,
}: ProposalFormProps) {
  const [step, setStep] = useState(0);
  const [errorScrollRequest, setErrorScrollRequest] = useState(0);
  const formCard = useRef<HTMLElement>(null);
  const displayedStep = useRef(step);

  useLayoutEffect(() => {
    const card = formCard.current;
    if (!card) return;
    if (displayedStep.current !== step) {
      displayedStep.current = step;
      card.scrollIntoView({ block: "start" });
      return;
    }
    if (errorScrollRequest === 0) return;

    const invalid = card.querySelector(".form-fields [aria-invalid='true'], .form-fields .field-error");
    const target = invalid?.closest(".form-field, .checkbox-group, .consent-field")
      ?? invalid ?? card.querySelector(".error-message");
    const bounds = target?.getBoundingClientRect();
    if (bounds && (bounds.top < 0 || bounds.bottom > window.innerHeight)) {
      target?.scrollIntoView({ block: "nearest" });
    }
  }, [errorScrollRequest, step]);

  const [errors, setErrors] = useState<string[]>([]);

  const [contactErrors, setContactErrors] =
    useState<Partial<Record<ContactField, string>>>({});

  const [attemptedSteps, setAttemptedSteps] =
  useState<number[]>([]);

  const [invalidMoneyText, setInvalidMoneyText] =
    useState<Partial<Record<MoneyField, string>>>({});

  const isReviewStep = step === FORM_STEPS.length - 1;

  const localValidationErrors = attemptedSteps.flatMap(
    (attemptedStep) =>
      validateSection(data, attemptedStep)
  );

  const relevantBackendErrors =
    getRelevantBackendErrors(data, validationErrors);

  const displayedErrors = [
    ...localValidationErrors,

    ...relevantBackendErrors.filter(
      (backendError) =>
        !localValidationErrors.some(
          (localError) =>
            localError.field === backendError.field &&
            localError.ruleCode === backendError.ruleCode
        )
    ),
  ];

  const currentSectionErrors = displayedErrors.filter(
    (error) =>
      getValidationField(error.field).step === step
  );

  function fieldError(
    field: string
  ): string | undefined {

    const messages = displayedErrors
      .filter((error) => error.field === field)
      .map((error) => error.message);

    const uniqueMessages = [...new Set(messages)];

    return uniqueMessages.length > 0
      ? uniqueMessages.join(" ")
      : undefined;
  }

  function update<K extends keyof ProposalFormData>(
    key: K,
    value: ProposalFormData[K]
  ) {
    onChange({ ...data, [key]: value });
  }

  function updateMoney(field: MoneyField, value: number | null, text: string) {
    setInvalidMoneyText((previous) => ({
      ...previous,
      [field]: Number.isNaN(value) ? text : undefined,
    }));
    switch (field) {
      case "annualIncome":
        update("annualIncome", value);
        break;
      case "sumAssured":
        update("coverageRequirements", { ...data.coverageRequirements, sumAssured: value });
        break;
      case "existingLifeCover":
        update("lifestyleDeclaration", { ...data.lifestyleDeclaration, existingLifeCover: value });
        break;
    }
  }

  /**
   * Validates an individual contact field when
   * the applicant moves away from it.
   */
  function handleContactBlur(field: ContactField) {

    setContactErrors((previous) => ({
      ...previous,
      [field]: validateContactField(
        field,
        data[field] ?? ""
      ),
    }));
  }

  /**
   * Revalidates previously invalid fields while
   * the applicant corrects their information.
   */
  function handleContactChange(
    field: ContactField,
    value: string
  ) {
    update(field, value);
    setErrors([]);

    if (contactErrors[field]) {
      setContactErrors((previous) => ({
        ...previous,
        [field]: validateContactField(field, value),
      }));
    }
  }

  function validateContact(): boolean {
    const problems = getContactErrors(data);

    setContactErrors(problems);

    return Object.keys(problems).length === 0;
  }

  function next() {
    if (busy) {
      return;
    }

    setErrors([]);

    setAttemptedSteps((previous) =>
      previous.includes(step)
        ? previous
        : [...previous, step]
    );

    const sectionErrors = validateSection(data, step);

    if (sectionErrors.length > 0) {

      if (step === 0) {
        validateContact();
      }

      setErrorScrollRequest((request) => request + 1);
      return;
    }

    setStep((current) =>
      Math.min(
        current + 1,
        FORM_STEPS.length - 1
      )
    );
  }

  async function submit() {
    if (busy) {
      return;
    }

    setErrors([]);

    const inputErrors = validateAllSections(data);

    if (inputErrors.length > 0) {

      const invalidSteps = [
        ...new Set(
          inputErrors.map(
            (error) =>
              getValidationField(error.field).step
          )
        ),
      ];

      setAttemptedSteps((previous) => [
        ...new Set([
          ...previous,
          ...invalidSteps,
        ]),
      ]);

      setErrors([
        "Complete the mandatory information before submitting your application.",
      ]);

      return;
    }

    await onSubmit();
  }

  function back() {
    setErrors([]);

    setStep((current) => Math.max(current - 1, 0));
  }

  function navigateToSection(targetStep: number) {

    if (busy) {
      return;
    }

    setErrors([]);
    setStep(targetStep);
  }

  /**
   * Only valid contact information is mandatory for
   * draft saving. Full insurance eligibility will
   * be evaluated during formal submission.
   */
  async function saveDraft() {
    setErrors([]);

    if (!validateContact()) {
      setStep(0);
      return;
    }

    // Drafts may omit an amount. Malformed input must never serialize as null.
    const amounts = [
      { value: data.annualIncome, step: 1 },
      { value: data.coverageRequirements.sumAssured, step: 2 },
      { value: data.lifestyleDeclaration.existingLifeCover, step: 5 },
    ];
    const invalidAmount = amounts.find(({ value }) => value !== null && !Number.isFinite(value));
    if (invalidAmount) {
      const targetStep = invalidAmount.step;
      setStep(targetStep);
      setAttemptedSteps((previous) => previous.includes(targetStep) ? previous : [...previous, targetStep]);
      setErrors(["Correct the amount before saving your draft."]);
      return;
    }

    await onSaveDraft();
  }

  return (
    <div className="form-workspace">
      <aside className="form-step-list" aria-label="Application steps">
        <p className="portal-eyebrow">Your application</p>
        <ol>
          {FORM_STEPS.map((name, index) => (
            <li key={name} aria-current={index === step ? "step" : undefined}>
              <span className="step-number" aria-hidden="true">{index + 1}</span>
              <span>{name}</span>
            </li>
          ))}
        </ol>
      </aside>
      <section className="application-card proposal-card" ref={formCard}>

        <div className="step-counter">
          Step {step + 1} of {FORM_STEPS.length}
        </div>

        <h1>{FORM_STEPS[step]}</h1>

        {!isReviewStep &&
          currentSectionErrors.length > 0 && (

            <p className="section-error-notice" role="status">

              {currentSectionErrors.length} validation{" "}
              {currentSectionErrors.length === 1
                ? "issue requires"
                : "issues require"}{" "}
              attention in this section.

              Review the indicated fields below.

            </p>

        )}

        <p className="field-hint">
          Fields marked <span className="required">*</span>{" "}
          are required.
        </p>

        {reference && (
          <p className="saved-indicator">
            Saved application — you can continue editing.
          </p>
        )}

        {errors.length > 0 && (
          <div className="error-message" role="alert">
            {errors.map((error) => (
              <p key={error}>{error}</p>
            ))}
          </div>
        )}

        {isReviewStep && (

          <ValidationErrors
            errors={displayedErrors}
            previousAttempt={previousAttempt}
            onNavigate={navigateToSection}
            disabled={busy}
          />

        )}

        {!isReviewStep &&
          currentSectionErrors.length > 0 && (

            <details className="section-validation-details">

              <summary>
                View issues in this section
              </summary>

              <ValidationErrors
                errors={currentSectionErrors}
                previousAttempt={previousAttempt}
                disabled={busy}
              />

            </details>

        )}

        <fieldset
          disabled={busy}
          className="form-fields"
        >

          {step === 0 && (
            <ApplicantIdentification
              data={data}
              contactErrors={contactErrors}
              fieldError={fieldError}
              onContactBlur={handleContactBlur}
              onContactChange={handleContactChange}
            />
          )}

          {step === 1 && (
            <PersonalDetails
              data={data}
              fieldError={fieldError}
              onChange={(changes) => onChange({ ...data, ...changes })}
              invalidMoneyText={invalidMoneyText.annualIncome}
              onIncomeChange={(value, text) => updateMoney("annualIncome", value, text)}
            />
          )}

          {step === 2 && (
            <CoverDetails
              cover={data.coverageRequirements}
              fieldError={fieldError}
              onChange={(changes) => update("coverageRequirements", { ...data.coverageRequirements, ...changes })}
              invalidMoneyText={invalidMoneyText.sumAssured}
              onSumAssuredChange={(value, text) => updateMoney("sumAssured", value, text)}
            />
          )}

          {step === 3 && (
            <HealthDetails
              health={data.healthDeclaration}
              fieldError={fieldError}
              onChange={(changes) => update("healthDeclaration", { ...data.healthDeclaration, ...changes })}
            />
          )}

          {step === 4 && (
            <SeriousMedicalDeclarations
              declaration={data.seriousMedicalDeclaration}
              fieldError={fieldError}
              onChange={(field, value) => update("seriousMedicalDeclaration", {
                ...data.seriousMedicalDeclaration,
                [field]: value,
              })}
            />
          )}

          {step === 5 && (
            <LifestyleDetails
              lifestyle={data.lifestyleDeclaration}
              fieldError={fieldError}
              onChange={(changes) => update("lifestyleDeclaration", { ...data.lifestyleDeclaration, ...changes })}
              invalidMoneyText={invalidMoneyText.existingLifeCover}
              onExistingCoverChange={(value, text) => updateMoney("existingLifeCover", value, text)}
            />
          )}

          {step === 6 && (
            <Declaration
              consent={data.consentDeclaration}
              fieldError={fieldError}
              onChange={(changes) => update("consentDeclaration", { ...data.consentDeclaration, ...changes })}
            />
          )}

          {isReviewStep && (
            <ReviewAndSubmit
              data={data}
              disabled={busy}
              onEdit={navigateToSection}
            />
          )}

        </fieldset>

        <div className="form-actions">

          {step > 0 && (
            <button
              type="button"
              className="secondary-button"
              onClick={back}
              disabled={busy}
            >
              Back
            </button>
          )}

          <div className="action-spacer" />

          {step > 0 && (
            <button
              type="button"
              className="secondary-button"
              onClick={saveDraft}
              disabled={busy}
            >
              {busy ? "Saving..." : "Save Draft"}
            </button>
          )}

          {step < FORM_STEPS.length - 1 ? (
            <button
              type="button"
              className="primary-button"
              onClick={next}
              disabled={busy}
            >
              Next
            </button>
          ) : (
            <button
              type="button"
              className="primary-button"
              onClick={submit}
              disabled={busy}
            >
              {busy ? "Submitting..." : "Submit Application"}
            </button>
          )}

        </div>

        {withdrawAction && <div className="draft-withdraw-action">{withdrawAction}</div>}

      </section>
    </div>
  );
}
