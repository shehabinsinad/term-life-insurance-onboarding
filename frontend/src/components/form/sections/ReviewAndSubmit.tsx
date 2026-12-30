import type { ReactNode } from "react";

import type { ProposalFormData } from "../../../types/proposal";
import { formatCurrency } from "../../../utils/formatters";

import {
  occupationOptions,
  medicalConditionOptions,
} from "../../../constants/riskOptions";

interface ReviewAndSubmitProps {
  data: ProposalFormData;
  onEdit: (step: number) => void;
  disabled: boolean;
}

interface ReviewSectionProps {
  title: string;
  step: number;
  onEdit: (step: number) => void;
  disabled: boolean;
  children: ReactNode;
}

function displayValue(
  value: string | number | null | undefined
): string {
  if (
    value === null ||
    value === undefined ||
    value === ""
  ) {
    return "Not provided";
  }

  return String(value);
}

function displayAnswer(value: boolean | null): string {
  if (value === null) {
    return "Not answered";
  }

  return value ? "Yes" : "No";
}

function displayMoney(value: number | null): string {
  if (value === null) return "Not provided";
  return Number.isFinite(value) ? formatCurrency(value) : "Invalid amount";
}

function displayOption(value: string | null): string {
  return value
    ? value.replaceAll("_", " ")
    : "Not selected";
}

function ReviewItem({
  label,
  value,
}: {
  label: string;
  value: string;
}) {
  return (
    <div className="review-item">
      <dt>{label}</dt>
      <dd>{value}</dd>
    </div>
  );
}

function ReviewSection({
  title,
  step,
  onEdit,
  disabled,
  children,
}: ReviewSectionProps) {
  return (
    <section className="review-section">

      <div className="review-section-header">
        <h3>{title}</h3>

        <button
          type="button"
          className="secondary-button"
          onClick={() => onEdit(step)}
          disabled={disabled}
          aria-label={`Edit ${title}`}
        >
          Edit
        </button>
      </div>

      <dl className="review-grid">
        {children}
      </dl>

    </section>
  );
}

export default function ReviewAndSubmit({
  data,
  onEdit,
  disabled,
}: ReviewAndSubmitProps) {

  const cover = data.coverageRequirements;
  const health = data.healthDeclaration;
  const serious = data.seriousMedicalDeclaration;
  const lifestyle = data.lifestyleDeclaration;
  const consent = data.consentDeclaration;

  const occupationLabel = occupationOptions.find(
    (option) => option.value === data.occupationCategory
  )?.label;

  function displayCategories(values: string[]): string {

    if (values.length === 0) {
      return "None selected";
    }

    return values
      .map(
        (value) =>
          medicalConditionOptions.find(
            (option) => option.value === value
          )?.label ?? displayOption(value)
      )
      .join(", ");
  }

  return (
    <div className="proposal-review">

      <p className="field-hint">
        Review your information carefully before submitting.
        You can return to any section using its Edit button.
        Insurance eligibility will be assessed after submission.
      </p>

      <ReviewSection
        title="Applicant Identification"
        step={0}
        onEdit={onEdit}
        disabled={disabled}
      >
        <ReviewItem
          label="Full name"
          value={displayValue(data.fullName)}
        />

        <ReviewItem
          label="Date of birth"
          value={displayValue(data.dateOfBirth)}
        />

        <ReviewItem
          label="Email"
          value={displayValue(data.email)}
        />

        <ReviewItem
          label="Mobile number"
          value={displayValue(data.phoneNumber)}
        />
      </ReviewSection>

      <ReviewSection
        title="Personal Details"
        step={1}
        onEdit={onEdit}
        disabled={disabled}
      >
        <ReviewItem
          label="Gender"
          value={displayOption(data.gender)}
        />

        <ReviewItem
          label="Address"
          value={displayValue(data.address)}
        />

        <ReviewItem
          label="Occupation"
          value={displayValue(data.occupation)}
        />

        <ReviewItem
          label="Occupation category"
          value={occupationLabel ?? "Not selected"}
        />

        <ReviewItem
          label="Annual income"
          value={displayMoney(data.annualIncome)}
        />
      </ReviewSection>

      <ReviewSection
        title="Cover Details"
        step={2}
        onEdit={onEdit}
        disabled={disabled}
      >
        <ReviewItem
          label="Sum assured"
          value={displayMoney(cover.sumAssured)}
        />

        <ReviewItem
          label="Policy term (years)"
          value={displayValue(cover.policyTerm)}
        />

        <ReviewItem
          label="Payment frequency"
          value={displayOption(cover.paymentFrequency)}
        />
      </ReviewSection>

      <ReviewSection
        title="Health Details"
        step={3}
        onEdit={onEdit}
        disabled={disabled}
      >
        <ReviewItem
          label="Height (cm)"
          value={displayValue(health.heightCm)}
        />

        <ReviewItem
          label="Weight (kg)"
          value={displayValue(health.weightKg)}
        />

        <ReviewItem
          label="Smoker"
          value={displayAnswer(health.smoker)}
        />

        <ReviewItem
          label="Consumes alcohol"
          value={displayAnswer(health.consumesAlcohol)}
        />

        <ReviewItem
          label="Pre-existing conditions"
          value={displayAnswer(
            health.hasPreExistingConditions
          )}
        />

        {health.hasPreExistingConditions === true && (
          <>
            <ReviewItem
              label="Medical categories"
              value={displayCategories(
                health.conditionCategories
              )}
            />

            <ReviewItem
              label="Additional medical details"
              value={displayValue(
                health.preExistingConditions
              )}
            />
          </>
        )}

        <ReviewItem
          label="Family medical history"
          value={displayAnswer(health.hasFamilyHistory)}
        />

        {health.hasFamilyHistory === true && (
          <>
            <ReviewItem
              label="Family history categories"
              value={displayCategories(
                health.familyHistoryCategories
              )}
            />

            <ReviewItem
              label="Family history details"
              value={displayValue(health.familyHistory)}
            />
          </>
        )}

        <ReviewItem
          label="Currently taking medication"
          value={displayAnswer(health.takesMedication)}
        />

        {health.takesMedication === true && (
          <ReviewItem
            label="Medication details"
            value={displayValue(health.medicationDetails)}
          />
        )}
      </ReviewSection>

      <ReviewSection
        title="Serious Medical Declarations"
        step={4}
        onEdit={onEdit}
        disabled={disabled}
      >
        <ReviewItem
          label="Current terminal illness"
          value={displayAnswer(serious.terminalIllness)}
        />

        <ReviewItem
          label="Cancer within the last 24 months"
          value={displayAnswer(serious.recentCancer)}
        />

        <ReviewItem
          label="Heart attack within the last 24 months"
          value={displayAnswer(serious.recentHeartAttack)}
        />

        <ReviewItem
          label="Stroke within the last 24 months"
          value={displayAnswer(serious.recentStroke)}
        />

        <ReviewItem
          label="Current end-stage organ failure"
          value={displayAnswer(serious.endStageOrganFailure)}
        />
      </ReviewSection>

      <ReviewSection
        title="Lifestyle Details"
        step={5}
        onEdit={onEdit}
        disabled={disabled}
      >
        <ReviewItem
          label="Hazardous hobbies"
          value={displayAnswer(
            lifestyle.hasHazardousHobbies
          )}
        />

        {lifestyle.hasHazardousHobbies === true && (
          <ReviewItem
            label="Hobby details"
            value={displayValue(lifestyle.hazardousHobbies)}
          />
        )}

        <ReviewItem
          label="High-risk travel"
          value={displayAnswer(
            lifestyle.travelsToHighRiskCountries
          )}
        />

        {lifestyle.travelsToHighRiskCountries === true && (
          <ReviewItem
            label="Travel details"
            value={displayValue(lifestyle.travelDetails)}
          />
        )}

        <ReviewItem
          label="Existing life cover"
          value={displayMoney(lifestyle.existingLifeCover)}
        />
      </ReviewSection>

      <ReviewSection
        title="Declaration"
        step={6}
        onEdit={onEdit}
        disabled={disabled}
      >
        <ReviewItem
          label="Information is true and complete"
          value={displayAnswer(consent.informationIsTrue)}
        />

        <ReviewItem
          label="Automated assessment consent"
          value={displayAnswer(
            consent.automatedAssessmentConsent
          )}
        />
      </ReviewSection>

    </div>
  );
}
