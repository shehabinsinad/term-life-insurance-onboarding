# Proposal intake

**ID** PROPOSAL · **Status** Implemented · **Dependencies** [AUTH](01-authentication-and-ownership.md), [ACCESS](02-application-access.md), [VAL](04-business-validation.md)

## Purpose, scope and actors

A signed-in owner captures facts about the life being assessed and saves partial drafts. Existing edits require an owned, eligible DRAFT. Reopen an INVALID proposal before editing. Applicant fields belong to the proposal and can match those of another account. Identity verification and payments are outside this flow.

## Requirements and rules

- **PROPOSAL-FR-01** The form shall support the eight ordered sections, local field/section validation, Back/Next and editing from review.
- **PROPOSAL-FR-02** An owner shall be able to save an incomplete draft with usable identification and representable input, and update that draft on subsequent saves.
- **PROPOSAL-FR-03** The form shall guard overlapping save/submit operations and warn before discarding unsaved changes. Saved input shall restore from server details.
- **PROPOSAL-FR-04** The form shall provide contextual guidance beside the four existing questions about pre-existing conditions, current terminal illness, hazardous hobbies and high-risk travel. The popovers shall support hover, keyboard focus, click or tap, Escape and outside dismissal. Long guidance shall scroll within the viewport.

| Section | Fields or action |
| --- | --- |
| Applicant Identification | Name, date of birth, email, Indian mobile. Next validates locally. |
| Personal Details | Gender, address, occupation, occupation category, annual income. |
| Cover Details | Sum assured, whole-year term, payment frequency. |
| Health Details | Height, weight, smoking, alcohol, condition and family-history flags/categories/details, medication and details. |
| Serious Medical Declarations | Current terminal illness, recent cancer, recent heart attack, recent stroke, current end-stage organ failure. |
| Lifestyle Details | Hazardous hobbies and details, high-risk travel and details, existing life cover. |
| Declaration | Truthfulness and automated assessment consent. |
| Review and Submit | Review current values, jump to an edit section and submit. |

Draft input requires valid name/contact fields and a nonfuture birth date. Phone normalizes to ten digits starting with 6–9 and accepts an optional +91 prefix. Storage confines name/email to 150/254, address to 1,000, occupation to 150, gender/frequency to 30, and declaration details to 2,000. Checked numeric fields require precision ≤18, scale −12 through 4 and absolute magnitude ≤999,999,999,999. These storage checks are separate from insurance eligibility.

The [questionnaire guidance](../docs/architecture.md#questionnaire-guidance) explains the dated list of destinations. The travel question covers current or planned travel. The examples introduce no destination-specific risk fields or new scoring rules.

## Flow, contract and errors

`POST /api/proposals/drafts` takes the draft command and returns `201` with application number, status and creation time. `PUT /api/proposals/current/draft` also takes the command and selected reference header and returns `200 ProposalView`. The routes require a JWT. Invalid input yields `400`, an unowned lookup yields `404`, and a lifecycle or open-account conflict yields `409`. Subsequent navigation reads the saved server view. [Validation](04-business-validation.md) defines submission separately.

## Acceptance and traceability

- Given missing identification fields, when Next is clicked, then feedback appears on step 1 and no contact-check HTTP request is made.
- Given usable identification and incomplete later sections, when a draft is saved and updated, then resuming opens the same draft with the updated fields.
- Given unsaved edits, when the owner attempts to leave, then the form warns before discarding them.
- Given any of the four guided questions, when the applicant hovers, focuses or taps its information button, then the matching guidance opens without changing the answer. Moving into the panel keeps it visible. Escape or an outside click dismisses it. The travel panel exposes all 25 destinations from the maintained snapshot at narrow widths through in-panel scrolling.
- Given the medical conditions question, when the applicant dismisses guidance and selects Yes, then the existing condition categories appear. Guidance interaction leaves the existing field validation, navigation and request shape intact.

[ProposalForm](../frontend/src/components/form/ProposalForm.tsx), [step definitions](../frontend/src/validation/validationFields.ts), [CreateDraftService](../backend/src/main/java/com/insurance/onboarding/application/proposal/CreateDraftService.java), [ProposalInputValidator](../backend/src/main/java/com/insurance/onboarding/application/proposal/ProposalInputValidator.java), [ProposalWorkflowIntegrationTest](../backend/src/test/java/com/insurance/onboarding/integration/ProposalWorkflowIntegrationTest.java). Navigation and warning behavior are also inspectable in frontend source.
