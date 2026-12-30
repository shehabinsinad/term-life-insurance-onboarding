# HTTP interface

The [React client](../frontend/src/api/proposalApi.ts) uses the Vite proxy locally. Spring exposes JSON at `http://localhost:8080`. Only the two authentication commands below are public. Supply `Authorization: Bearer <access-token>` on every applicant request, including lists. JSON commands use `Content-Type: application/json`.

## Account and selection

| Method and path | Input | Success |
| --- | --- | --- |
| POST `/api/auth/register` | fullName, email, password | 201 session |
| POST `/api/auth/login` | email, password | 200 session |
| GET `/api/proposals` | Current principal | 200 account summaries including closed applications |
| GET `/api/proposals/current` | Selection header | 200 saved view, including an issued contract when applicable |
| GET `/api/policies` | Current principal | 200 owner-only array, newest issuance first, possibly empty |
| GET `/api/policies/{policyNumber}` | Issued number in the path | 200 policyholder name and issued contract |

[Session shape and expiry](../specs/01-authentication-and-ownership.md) · [Summary fields](../specs/02-application-access.md). For proposal routes containing `/current`, send `X-Application-Reference` with the selected list item's `applicationReference`. This is a selector on a stateless request. The server derives ownership from the JWT. A missing required header returns 400. A supplied unknown or unowned reference returns 404.

[Policy list](../specs/08-policy-issuance.md) uses no proposal header. A detail request returns `{policyholderName, policy}`. The [policy projection](../backend/src/main/java/com/insurance/onboarding/application/view/ApplicantPolicyView.java) includes policy number, cover, term, age, dates, premium, installments and exclusions. Missing, malformed and other owners’ numbers produce the same 404 response for a matched detail route. The collection and detail endpoints are read-only.

## Application commands

All paths in this table are relative to **`/api/proposals`**. Use the [form contract](../specs/03-proposal-intake.md) and [draft command](../backend/src/main/java/com/insurance/onboarding/application/proposal/CreateDraftCommand.java) for field names. The reference goes in the header even on a bodyless action.

| Method and path | Input | Successful result |
| --- | --- | --- |
| POST `/drafts` | Partial questionnaire | 201 reference, status and creation timestamp |
| PUT `/current/draft` | Edited draft | 200 saved detail |
| POST `/submissions` | Complete questionnaire without prior save | 201 submission outcome |
| POST `/current/submission` | Complete edited draft | 200 submission outcome |
| POST `/current/reopening` | No body | 200 correctable invalid record becomes draft |
| POST `/current/withdrawal` | `reasonCode`, plus `otherReason` for OTHER | 200 withdrawn view. [Allowed reasons](../specs/09-application-lifecycle.md) |
| POST `/current/offer/rejection` | No body | 200 rejected view |
| POST `/current/offer/acceptance` | Exactly `{"termsAccepted":true}` | 200 issued view, including on a successful replay |

[Submission](../specs/04-business-validation.md) returns `{applicationReference,status,persisted,errors}`. A persisted INVALID result is a successful write with correctable errors. An unpersisted validation result returns 422. Other failures include malformed commands (400), invalid or expired authentication (401), account or state conflicts (409), and unsupported media type (415). Controllers use the [error handler](../backend/src/main/java/com/insurance/onboarding/presentation/exception/GlobalExceptionHandler.java) for mapped errors. Security can reject the request before the controller runs.

## Reading an outcome

1. The portal reads the [proposal view](../backend/src/main/java/com/insurance/onboarding/application/view/ProposalView.java) after submission. It includes status, details, times, validation errors, filtered history and applicable underwriting or policy data. A read can commit overdue draft expiry.
2. While validation has succeeded or assessment is running, the browser polls the same detail route. The [outcome projection](../backend/src/main/java/com/insurance/onboarding/application/view/ApplicantUnderwritingProjectionService.java) withholds internal evidence. An open offer includes terms and a payment schedule. Referral and technical pending have no actionable offer.
3. After acceptance, My Applications returns the issued snapshot. My Policies lists the same contract separately. Selecting it triggers one detail call.

Spring calls FastAPI directly. [The prediction contract](../specs/06-ml-risk-assessment.md) describes `POST /predict`, `GET /health` and `GET /ready`. This traffic is visible in service diagnostics rather than the browser Network tab.
