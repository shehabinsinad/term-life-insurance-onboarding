export const FORM_STEPS = [
  "Applicant Identification",
  "Personal Details",
  "Cover Details",
  "Health Details",
  "Serious Medical Declarations",
  "Lifestyle Details",
  "Declaration",
  "Review and Submit",
] as const;

interface ValidationField {
  step: number;
  label: string;
}

const VALIDATION_FIELDS: Record<
  string,
  ValidationField
> = {
  // Step 1 — Applicant identification
  fullName: { step: 0, label: "Full name" },
  dateOfBirth: { step: 0, label: "Date of birth" },
  email: { step: 0, label: "Email address" },
  phoneNumber: { step: 0, label: "Mobile number" },

  // Step 2 — Personal details
  gender: { step: 1, label: "Gender" },
  address: { step: 1, label: "Residential address" },
  occupation: { step: 1, label: "Occupation" },
  occupationCategory: {
    step: 1,
    label: "Occupation category",
  },
  annualIncome: { step: 1, label: "Annual income" },

  // Step 3 — Cover details
  sumAssured: { step: 2, label: "Sum assured" },
  policyTerm: { step: 2, label: "Policy term" },
  paymentFrequency: {
    step: 2,
    label: "Payment frequency",
  },

  // Step 4 — Health details
  heightCm: { step: 3, label: "Height" },
  weightKg: { step: 3, label: "Weight" },
  bmi: { step: 3, label: "Body mass index" },
  smoker: { step: 3, label: "Smoking declaration" },
  consumesAlcohol: {
    step: 3,
    label: "Alcohol declaration",
  },
  hasPreExistingConditions: {
    step: 3,
    label: "Pre-existing conditions",
  },
  conditionCategories: {
    step: 3,
    label: "Pre-existing condition categories",
  },
  preExistingConditions: {
    step: 3,
    label: "Additional medical details",
  },
  hasFamilyHistory: {
    step: 3,
    label: "Family medical history",
  },
  familyHistoryCategories: {
    step: 3,
    label: "Family history categories",
  },
  familyHistory: {
    step: 3,
    label: "Family history details",
  },
  takesMedication: {
    step: 3,
    label: "Medication declaration",
  },
  medicationDetails: {
    step: 3,
    label: "Medication details",
  },

  // Step 5 — Serious medical declarations
  "seriousMedicalDeclaration.terminalIllness": {
    step: 4,
    label: "Current terminal illness",
  },
  "seriousMedicalDeclaration.recentCancer": {
    step: 4,
    label: "Recent cancer",
  },
  "seriousMedicalDeclaration.recentHeartAttack": {
    step: 4,
    label: "Recent heart attack",
  },
  "seriousMedicalDeclaration.recentStroke": {
    step: 4,
    label: "Recent stroke",
  },
  "seriousMedicalDeclaration.endStageOrganFailure": {
    step: 4,
    label: "Current end-stage organ failure",
  },

  // Step 6 — Lifestyle details
  hasHazardousHobbies: {
    step: 5,
    label: "Hazardous hobbies",
  },
  hazardousHobbies: {
    step: 5,
    label: "Hazardous hobby details",
  },
  travelsToHighRiskCountries: {
    step: 5,
    label: "High-risk travel",
  },
  travelDetails: {
    step: 5,
    label: "Travel details",
  },
  existingLifeCover: {
    step: 5,
    label: "Existing life insurance cover",
  },

  // Step 7 — Declaration
  informationIsTrue: {
    step: 6,
    label: "Information accuracy declaration",
  },
  automatedAssessmentConsent: {
    step: 6,
    label: "Automated assessment consent",
  },

  // Application-level errors
  identity: {
    step: 0,
    label: "Applicant identity",
  },
  applicantIdentity: {
    step: 0,
    label: "Applicant identity",
  },
  proposal: {
    step: 7,
    label: "Application",
  },
  status: {
    step: 7,
    label: "Application status",
  },
};

export function getValidationField(
  field: string
): ValidationField {

  return VALIDATION_FIELDS[field] ?? {
    step: 7,
    label: "Application",
  };
}
