import type {
  ProposalFormData,
  ValidationError,
} from "../types/proposal";

import { getContactErrors } from "./contactValidation";

import { FORM_STEPS } from "./validationFields";

export function validateSection(
  data: ProposalFormData,
  step: number
): ValidationError[] {

  const errors: ValidationError[] = [];

  function addError(
    field: string,
    message: string,
    ruleCode = "V1"
  ) {
    errors.push({
      ruleCode,
      field,
      message,
    });
  }

  function requireText(
    field: string,
    value: string | null | undefined,
    message: string
  ) {
    if (!value?.trim()) {
      addError(field, message);
    }
  }

  function requireNumber(
    field: string,
    value: number | null | undefined,
    message: string
  ) {
    if (value == null) {
      addError(field, message);
    } else if (!Number.isFinite(value)) {
      addError(field, "Enter a valid number.");
    }
  }

  function requireAnswer(
    field: string,
    value: boolean | null | undefined,
    message: string
  ) {
    if (typeof value !== "boolean") {
      addError(field, message);
    }
  }

  function requireCategories(
    field: string,
    categories: readonly string[],
    message: string
  ) {
    if (categories.length === 0) {
      addError(field, message);
    }
  }

  const cover = data.coverageRequirements;
  const health = data.healthDeclaration;
  const serious = data.seriousMedicalDeclaration;
  const lifestyle = data.lifestyleDeclaration;
  const consent = data.consentDeclaration;

  switch (step) {

    // Applicant Identification
    case 0: {
      const contactErrors = getContactErrors(data);

      for (const [field, message] of
        Object.entries(contactErrors)) {

        if (message) {
          addError(field, message);
        }
      }

      break;
    }

    // Personal Details
    case 1: {
      requireText(
        "gender",
        data.gender,
        "Select your gender."
      );

      requireText(
        "address",
        data.address,
        "Enter your residential address."
      );

      requireText(
        "occupation",
        data.occupation,
        "Enter your occupation."
      );

      requireText(
        "occupationCategory",
        data.occupationCategory,
        "Select an occupation category."
      );

      requireNumber(
        "annualIncome",
        data.annualIncome,
        "Enter your annual income."
      );

      break;
    }

    // Cover Details
    case 2: {
      requireNumber(
        "sumAssured",
        cover.sumAssured,
        "Enter the requested sum assured."
      );

      requireNumber(
        "policyTerm",
        cover.policyTerm,
        "Enter the policy term."
      );

      if (
        cover.policyTerm !== null &&
        Number.isFinite(cover.policyTerm) &&
        !Number.isInteger(cover.policyTerm)
      ) {
        addError("policyTerm", "Enter the policy term as a whole number.");
      }

      requireText(
        "paymentFrequency",
        cover.paymentFrequency,
        "Select a premium payment frequency."
      );

      break;
    }

    // Health Details
    case 3: {
      requireNumber(
        "heightCm",
        health.heightCm,
        "Enter your height."
      );

      requireNumber(
        "weightKg",
        health.weightKg,
        "Enter your weight."
      );

      requireAnswer(
        "smoker",
        health.smoker,
        "Select Yes or No for smoking."
      );

      requireAnswer(
        "consumesAlcohol",
        health.consumesAlcohol,
        "Select Yes or No for alcohol consumption."
      );

      requireAnswer(
        "hasPreExistingConditions",
        health.hasPreExistingConditions,
        "Answer the pre-existing conditions question."
      );

      if (health.hasPreExistingConditions === true) {

        requireCategories(
          "conditionCategories",
          health.conditionCategories,
          "Select at least one medical condition."
        );

        if (health.conditionCategories.includes("OTHER")) {

          requireText(
            "preExistingConditions",
            health.preExistingConditions,
            "Provide details for the Other medical condition."
          );
        }
      }

      requireAnswer(
        "hasFamilyHistory",
        health.hasFamilyHistory,
        "Answer the family medical history question."
      );

      if (health.hasFamilyHistory === true) {

        requireCategories(
          "familyHistoryCategories",
          health.familyHistoryCategories,
          "Select at least one family history category."
        );

        if (health.familyHistoryCategories.includes("OTHER")) {

          requireText(
            "familyHistory",
            health.familyHistory,
            "Provide details for the Other family history category."
          );
        }
      }

      requireAnswer(
        "takesMedication",
        health.takesMedication,
        "Answer the medication question."
      );

      if (health.takesMedication === true) {

        requireText(
          "medicationDetails",
          health.medicationDetails,
          "Provide your medication details."
        );
      }

      break;
    }

    // Serious Medical Declarations
    case 4: {
      requireAnswer(
        "seriousMedicalDeclaration.terminalIllness",
        serious.terminalIllness,
        "Select Yes or No for current terminal illness."
      );

      requireAnswer(
        "seriousMedicalDeclaration.recentCancer",
        serious.recentCancer,
        "Select Yes or No for recent cancer."
      );

      requireAnswer(
        "seriousMedicalDeclaration.recentHeartAttack",
        serious.recentHeartAttack,
        "Select Yes or No for a recent heart attack."
      );

      requireAnswer(
        "seriousMedicalDeclaration.recentStroke",
        serious.recentStroke,
        "Select Yes or No for a recent stroke."
      );

      requireAnswer(
        "seriousMedicalDeclaration.endStageOrganFailure",
        serious.endStageOrganFailure,
        "Select Yes or No for end-stage organ failure."
      );

      break;
    }

    // Lifestyle Details
    case 5: {
      requireAnswer(
        "hasHazardousHobbies",
        lifestyle.hasHazardousHobbies,
        "Answer the hazardous hobbies question."
      );

      if (lifestyle.hasHazardousHobbies === true) {

        requireText(
          "hazardousHobbies",
          lifestyle.hazardousHobbies,
          "Describe your hazardous hobbies."
        );
      }

      requireAnswer(
        "travelsToHighRiskCountries",
        lifestyle.travelsToHighRiskCountries,
        "Answer the high-risk travel question."
      );

      if (lifestyle.travelsToHighRiskCountries === true) {

        requireText(
          "travelDetails",
          lifestyle.travelDetails,
          "Provide your travel details."
        );
      }

      requireNumber(
        "existingLifeCover",
        lifestyle.existingLifeCover,
        "Enter existing life cover, or 0 if none."
      );

      break;
    }

    // Declaration
    case 6: {
      if (consent.informationIsTrue !== true) {

        addError(
          "informationIsTrue",
          "Confirm that the information is true.",
          "V8"
        );
      }

      if (consent.automatedAssessmentConsent !== true) {

        addError(
          "automatedAssessmentConsent",
          "Consent to automated assessment is required.",
          "V8"
        );
      }

      break;
    }
  }

  return errors;
}

/**
 * Checks mandatory input completeness across the
 * application, excluding the read-only review step.
 */
export function validateAllSections(
  data: ProposalFormData
): ValidationError[] {

  return FORM_STEPS
    .slice(0, -1)
    .flatMap((_, step) =>
      validateSection(data, step)
    );
}

// These V1 fields have a single server check that the form can recheck locally.
const RECHECKABLE_REQUIRED_FIELDS = new Set([
  "address",
  "occupation",
  "occupationCategory",
  "annualIncome",
  "sumAssured",
  "policyTerm",
  "heightCm",
  "weightKg",
  "smoker",
  "consumesAlcohol",
  "hasPreExistingConditions",
  "conditionCategories",
  "preExistingConditions",
  "hasFamilyHistory",
  "familyHistoryCategories",
  "familyHistory",
  "takesMedication",
  "medicationDetails",
  "seriousMedicalDeclaration.terminalIllness",
  "seriousMedicalDeclaration.recentCancer",
  "seriousMedicalDeclaration.recentHeartAttack",
  "seriousMedicalDeclaration.recentStroke",
  "seriousMedicalDeclaration.endStageOrganFailure",
  "hasHazardousHobbies",
  "hazardousHobbies",
  "travelsToHighRiskCountries",
  "travelDetails",
  "existingLifeCover",
]);

export function getRelevantBackendErrors(
  data: ProposalFormData,
  backendErrors: ValidationError[]
): ValidationError[] {
  if (backendErrors.length === 0) return backendErrors;

  const currentInputErrors = validateAllSections(data);
  return backendErrors.filter((error) => {
    const canRecheckRequiredField =
      error.ruleCode === "V1" && RECHECKABLE_REQUIRED_FIELDS.has(error.field);
    const canRecheckConsent =
      error.ruleCode === "V8" &&
      (error.field === "informationIsTrue" || error.field === "automatedAssessmentConsent");

    // Some V1 fields also have server-only format or allowed-value checks.
    // Keep those errors, and business errors, until the server checks again.
    if (!canRecheckRequiredField && !canRecheckConsent) return true;

    return currentInputErrors.some(
      (current) => current.field === error.field && current.ruleCode === error.ruleCode
    );
  });
}
