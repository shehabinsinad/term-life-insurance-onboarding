/**
 * Represents the application form data expected by the backend.
 * Null represents information that has not yet been provided.
 */

export type OccupationCategory =
  | "OFFICE"
  | "LIGHT_MANUAL"
  | "HEAVY_MANUAL"
  | "HAZARDOUS";

export type MedicalConditionCategory =
  | "CARDIOVASCULAR"
  | "RESPIRATORY"
  | "DIABETES"
  | "CANCER_HISTORY"
  | "RENAL"
  | "OTHER";

export type ProposalStatus =
  | "DRAFT"
  | "SUBMITTED"
  | "INVALID"
  | "VALIDATED"
  | "UNDER_UNDERWRITING"
  | "ACCEPTED"
  | "ACCEPTED_WITH_TERMS"
  | "REFERRED_TO_UNDERWRITER"
  | "PENDING"
  | "OFFER_ACCEPTED"
  | "OFFER_REJECTED"
  | "POLICY_ISSUED"
  | "WITHDRAWN"
  | "EXPIRED";

interface CoverageRequirements {
  sumAssured: number | null;
  policyTerm: number | null;
  paymentFrequency: string | null;
}

export interface HealthDeclaration {
  heightCm: number | null;
  weightKg: number | null;

  smoker: boolean | null;
  consumesAlcohol: boolean | null;

  hasPreExistingConditions: boolean | null;
  conditionCategories: MedicalConditionCategory[];
  preExistingConditions: string | null;

  hasFamilyHistory: boolean | null;
  familyHistoryCategories: MedicalConditionCategory[];
  familyHistory: string | null;

  takesMedication: boolean | null;
  medicationDetails: string | null;
}

export interface SeriousMedicalDeclaration {
  terminalIllness: boolean | null;
  recentCancer: boolean | null;
  recentHeartAttack: boolean | null;
  recentStroke: boolean | null;
  endStageOrganFailure: boolean | null;
}

export interface LifestyleDeclaration {
  hasHazardousHobbies: boolean | null;
  hazardousHobbies: string | null;
  travelsToHighRiskCountries: boolean | null;
  travelDetails: string | null;
  existingLifeCover: number | null;
}

interface ConsentDeclaration {
  informationIsTrue: boolean | null;
  automatedAssessmentConsent: boolean | null;
}

export interface ProposalFormData {
  fullName: string;
  email: string;
  phoneNumber: string;

  dateOfBirth: string | null;
  gender: string | null;
  address: string | null;

  occupation: string | null;
  occupationCategory: OccupationCategory | null;
  annualIncome: number | null;

  coverageRequirements: CoverageRequirements;
  healthDeclaration: HealthDeclaration;
  lifestyleDeclaration: LifestyleDeclaration;
  consentDeclaration: ConsentDeclaration;
  seriousMedicalDeclaration: SeriousMedicalDeclaration;
}

export interface CreateDraftResult {
  applicationReference: string;
  status: ProposalStatus;
  createdAt: string;
}

/** Financial amounts on both screens come from the issued contract. */
export interface PolicySummary {
  policyNumber: string;
  sumAssured: number;
  policyTerm: number;
  annualPremium: number;
  paymentFrequency: PaymentFrequency;
  commencementDate: string;
}

export interface ApplicantPolicyDetails {
  policyholderName: string;
  policy: ApplicantPolicyView;
}

export interface ApplicantPolicyView {
  policyNumber: string;

  sumAssured: number;

  policyTerm: number;

  entryAge: number;

  commencementDate: string;

  maturityDate: string;

  issuedAt: string;

  premium: ApplicantPremiumView;

  exclusions: ApplicantCoverageExclusionView[];
}

/**
 * Explicit applicant confirmation required
 * before accepting an insurance offer.
 */
export interface AcceptInsuranceOfferRequest {
  termsAccepted: true;
}

export interface WithdrawProposalRequest {
  reasonCode: "NO_LONGER_NEEDED" | "PREMIUM_TOO_EXPENSIVE" | "CHOSEN_ANOTHER_PROVIDER"
    | "RECONSIDER_DETAILS" | "APPLY_LATER" | "OTHER";
  otherReason?: string;
}

export interface ValidationError {
  ruleCode: string;
  field: string;
  message: string;
}

export interface SubmissionResult {
  applicationReference: string | null;
  status: ProposalStatus | null;
  persisted: boolean;
  errors: ValidationError[];
}

export interface DecisionHistoryEntry {
  eventType: DecisionEventType;
  occurredAt: string;
}

export interface ProposalSummary {
  applicationReference: string;
  status: ProposalStatus;
  createdAt: string;
  updatedAt: string;
  sumAssured: number | null;
}

export interface ProposalView {
  status: ProposalStatus;
  createdAt: string;
  updatedAt: string;

  validationErrors: ValidationError[];
  history: DecisionHistoryEntry[];

  underwriting?: ApplicantUnderwritingView | null;
  policy: ApplicantPolicyView | null;

  details: {
    applicantDetails: {
      fullName: string;

      contactDetails: {
        email: string;
        phoneNumber: string;
      };

      dateOfBirth: string | null;
      gender: string | null;
      address: string | null;

      occupation: string | null;
      occupationCategory: OccupationCategory | null;
      annualIncome: number | null;
    };

    coverageRequirements: CoverageRequirements;
    healthDeclaration: HealthDeclaration;
    lifestyleDeclaration: LifestyleDeclaration;
    consentDeclaration: ConsentDeclaration;
    seriousMedicalDeclaration: SeriousMedicalDeclaration;
  };
}

function createEmptyHealthDeclaration():
  HealthDeclaration {

  return {
    heightCm: null,
    weightKg: null,

    smoker: null,
    consumesAlcohol: null,

    hasPreExistingConditions: null,
    conditionCategories: [],
    preExistingConditions: null,

    hasFamilyHistory: null,
    familyHistoryCategories: [],
    familyHistory: null,

    takesMedication: null,
    medicationDetails: null,
  };
}

function createEmptySeriousMedicalDeclaration():
  SeriousMedicalDeclaration {

  return {
    terminalIllness: null,
    recentCancer: null,
    recentHeartAttack: null,
    recentStroke: null,
    endStageOrganFailure: null,
  };
}

export function createEmptyProposal(): ProposalFormData {

  return {
    fullName: "",
    email: "",
    phoneNumber: "",

    dateOfBirth: null,
    gender: null,
    address: null,

    occupation: null,
    occupationCategory: null,
    annualIncome: null,

    coverageRequirements: {
      sumAssured: null,
      policyTerm: null,
      paymentFrequency: null,
    },

    healthDeclaration: createEmptyHealthDeclaration(),

    lifestyleDeclaration: {
      hasHazardousHobbies: null,
      hazardousHobbies: null,
      travelsToHighRiskCountries: null,
      travelDetails: null,
      existingLifeCover: null,
    },

    consentDeclaration: {
      informationIsTrue: null,
      automatedAssessmentConsent: null,
    },

    seriousMedicalDeclaration:
      createEmptySeriousMedicalDeclaration(),
  };
}

/**
 * Converts the backend's nested proposal response into
 * the form structure used for creation and updates.
 */
export function toFormData(
  proposal: ProposalView
): ProposalFormData {

  const details = proposal.details;
  const applicant = details.applicantDetails;

  return {
    fullName: applicant.fullName,
    email: applicant.contactDetails.email,
    phoneNumber: applicant.contactDetails.phoneNumber,

    dateOfBirth: applicant.dateOfBirth,
    gender: applicant.gender,
    address: applicant.address,

    occupation: applicant.occupation,

    occupationCategory:
      applicant.occupationCategory ?? null,

    annualIncome: applicant.annualIncome,

    coverageRequirements: details.coverageRequirements,

    healthDeclaration: {
      ...createEmptyHealthDeclaration(),
      ...details.healthDeclaration,

      conditionCategories:
        details.healthDeclaration?.conditionCategories ?? [],

      familyHistoryCategories:
        details.healthDeclaration?.familyHistoryCategories ?? [],
    },

    lifestyleDeclaration: details.lifestyleDeclaration,

    consentDeclaration: details.consentDeclaration,

    seriousMedicalDeclaration: {
      ...createEmptySeriousMedicalDeclaration(),
      ...details.seriousMedicalDeclaration,
    },
  };
}
type ApplicantUnderwritingOutcome =
  | "AWAITING_ASSESSMENT"
  | "ASSESSMENT_IN_PROGRESS"
  | "ACCEPTED"
  | "ACCEPTED_WITH_TERMS"
  | "REFERRED_TO_UNDERWRITER"
  | "PENDING";

export type ApplicantRiskBand = "LOW" | "MEDIUM";

type RiskFactorDirection =
  | "INCREASES_ESTIMATED_RISK"
  | "DECREASES_ESTIMATED_RISK";

export interface ApplicantRiskFactorView {
  label: string;
  description: string;
  direction: RiskFactorDirection;
}

interface ApplicantCoverageExclusionView {
  code: string;
  label: string;
  description: string;
}

type PaymentFrequency =
  | "MONTHLY"
  | "QUARTERLY"
  | "HALF_YEARLY"
  | "ANNUALLY";

export type DecisionEventType =
  | "DRAFT_CREATED"
  | "DRAFT_EXPIRED"
  | "SUBMITTED"
  | "VALIDATION_PASSED"
  | "VALIDATION_FAILED"
  | "REOPENED_FOR_CORRECTION"
  | "UNDERWRITING_ASSESSMENT_COMPLETED"
  | "UNDERWRITING_PENDING"
  | "INSURANCE_OFFER_CREATED"
  | "INSURANCE_OFFER_WITHDRAWN"
  | "WITHDRAWN"
  | "INSURANCE_OFFER_ACCEPTED"
  | "INSURANCE_OFFER_REJECTED"
  | "POLICY_ISSUED";

type InsuranceOfferStatus =
  | "OPEN"
  | "ACCEPTED"
  | "REJECTED"
  | "WITHDRAWN";

  interface ApplicantPaymentScheduleView {
  frequency: PaymentFrequency;
  installmentsPerYear: number;
  regularInstallment: number;
  finalInstallment: number;
}

interface ApplicantPremiumView {
  currency: "INR";
  standardAnnualPremium: number;
  loadingPercentage: number;
  loadingAmount: number;
  annualPremium: number;
  paymentSchedule: ApplicantPaymentScheduleView;
}

export interface ApplicantInsuranceOfferView {
  status: InsuranceOfferStatus;
  sumAssured: number;
  policyTerm: number;
  entryAge: number;
  createdAt: string;
  premium: ApplicantPremiumView;
  exclusions: ApplicantCoverageExclusionView[];
}

interface ApplicantUnderwritingViewBase {
  message: string;
  outcome: ApplicantUnderwritingOutcome;
}

interface AcceptedUnderwritingView
  extends ApplicantUnderwritingViewBase {
  outcome: "ACCEPTED" | "ACCEPTED_WITH_TERMS";
  riskBand: ApplicantRiskBand;
  riskFactors: ApplicantRiskFactorView[];
  offer: ApplicantInsuranceOfferView;
}

interface StatusOnlyUnderwritingView
  extends ApplicantUnderwritingViewBase {
  outcome:
    | "AWAITING_ASSESSMENT"
    | "ASSESSMENT_IN_PROGRESS"
    | "REFERRED_TO_UNDERWRITER"
    | "PENDING";

  riskBand?: null;
  riskFactors: ApplicantRiskFactorView[];
  offer?: null;
}

export type ApplicantUnderwritingView =
  | AcceptedUnderwritingView
  | StatusOnlyUnderwritingView;
