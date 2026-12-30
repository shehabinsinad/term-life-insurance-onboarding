# Business validation

**ID** VAL · **Status** Implemented · **Dependencies** [PROPOSAL](03-proposal-intake.md), [LIFE](09-application-lifecycle.md), [DATA](10-data-integrity-and-concurrency.md)

## Purpose, scope and actors

An authenticated owner submits a new application or an owned current draft. Frontend checks help the user complete the form. Java is authoritative for input representation, insurance eligibility and lifecycle. ML begins only after a valid submission is committed.

## Requirements and rules

- **VAL-FR-01** The backend shall evaluate applicable independent rules and return field-level validation errors together.
- **VAL-FR-02** An otherwise storable insurance validation failure shall persist as INVALID. Unusable identification or unrepresentable values shall not create a proposal or overwrite the existing draft.
- **VAL-FR-03** The owner shall be able to reopen INVALID to DRAFT, correct the application and resubmit it under the same identifier. The new submission gets a new assessment date.
- **VAL-FR-04** Only a committed VALIDATED submission shall trigger the underwriting dispatch path.

| Rule | Implemented boundary |
| --- | --- |
| V1 | Required application facts and valid identification, gender and payment frequency. All five serious answers are required. A Yes for conditions or family history requires a category, with details for Other. A Yes for medication, hazardous hobbies or high-risk travel requires corresponding details. |
| V2 | Completed entry age 18–65 inclusive, on the submission date in Asia/Kolkata. Missing or unusable DOB is reported through required/format validation. |
| V3 | Requested cover ₹50,000–₹2,000,000 inclusive. |
| V4 | Whole-year term 5–30 inclusive. Entry age plus term ≤75. |
| V5 | Height 100–250 cm, weight 25–350 kg and BMI 12–60 inclusive. Compare exact BMI against the bounds before rounding the displayed BMI. |
| V6 | Annual income >0, existing life cover ≥0, and requested plus existing cover ≤20 × annual income. |
| V7 | **Retired.** Historical applicant-duplicate errors remain readable. A second open proposal for the same owner returns `409 ACCOUNT_OPEN_PROPOSAL`. Separate owners may use the same applicant details. |
| V8 | Truthfulness and automated assessment consent must both be explicitly true. |
| V9 | Details/categories require the corresponding Yes. Serious answers must not contradict a denial of pre-existing conditions. Recent cancer requires Cancer History, and recent heart attack or stroke requires Cardiovascular. |
| V10 | The domain permits only [valid lifecycle transitions](09-application-lifecycle.md). |

## Flow, contract and errors

`POST /api/proposals/submissions` returns `201` for a persisted result. `POST /api/proposals/current/submission` takes the selected reference header and returns `200` for a persisted result. Both take the same draft command with bearer authentication. A `SubmissionResult` contains reference, status, persisted and errors. Failure to persist due to input returns `422` with structured errors. Malformed JSON yields `400`, unknown/unowned references yield `404`, and open-account or lifecycle conflicts yield `409`. Persisted INVALID is a successful write with failed eligibility. The existing assessment date is retained for later ML and pricing.

## Acceptance and traceability

- Given representable input breaking age and financial rules, when it is submitted, then both violations appear, the proposal is INVALID and no underwriting runs.
- Given an existing draft and unusable identification or storage input, when submitted, then it returns 422 and the draft remains unchanged.
- Given a correctable INVALID application, when reopened, corrected and resubmitted, then it reuses the identifier and appends new history without rewriting the earlier result.

[ProposalValidator](../backend/src/main/java/com/insurance/onboarding/domain/proposal/validation/ProposalValidator.java), [TermLifeEligibilityRules](../backend/src/main/java/com/insurance/onboarding/domain/proposal/validation/TermLifeEligibilityRules.java), [SubmitProposalService](../backend/src/main/java/com/insurance/onboarding/application/proposal/SubmitProposalService.java), [business validation tests](../backend/src/test/java/com/insurance/onboarding/application/proposal/ProposalBusinessValidationTest.java), [proposal workflow tests](../backend/src/test/java/com/insurance/onboarding/integration/ProposalWorkflowIntegrationTest.java). Thresholds are prototype rules rather than general insurability criteria.
