# Application access

**ID** ACCESS · **Status** Implemented · **Dependencies** [AUTH](01-authentication-and-ownership.md), [LIFE](09-application-lifecycle.md), [DATA](10-data-integrity-and-concurrency.md)

## Purpose, scope and actors

The authenticated owner can resume the current application and view older ones after signing in. Search, pagination and administrative access are outside scope.

## Requirements and rules

- **ACCESS-FR-01** Home shall show **Continue Application** if an open application exists or **Start Application** after a successful response containing none. A failed list shall offer retry without enabling Start from presumed empty data.
- **ACCESS-FR-02** My Applications shall list owner-only summaries, open first and then by latest update within each group, with number, status, update date and cover where present.
- **ACCESS-FR-03** Selection shall open the current draft or status view with applicable correction, processing, offer or policy content.
- **ACCESS-FR-04** Users shall resume without entering or copying an identifier. The client may use the selected application number in memory for API calls. Manual lookup and reference browser storage are retired.
- **ACCESS-FR-05** A stale creation conflict shall let the owner return to My Applications, with unsaved-change protection.
- **ACCESS-FR-06** Home shall provide My Applications and My Policies alongside Start or Continue. My Applications retains the full history including issued applications. My Policies lists only the owner's issued contracts, with View Policy and Back to My Policies. Neither list changes open-application eligibility.

## Flow, contract and errors

After sign-in, Home calls `GET /api/proposals` with the JWT. It receives a no-store `200` array of `{applicationReference,status,createdAt,updatedAt,sumAssured}`. Cover can be null. The read-only projection reports overdue drafts as `EXPIRED` without updating history. Home and the list cancel obsolete requests on navigation/logout.

Continue or selecting a row calls `GET /api/proposals/current` with JWT and `X-Application-Reference` → `200 ProposalView`. Unknown or unowned references return `404`. DRAFT opens the form and INVALID opens correction feedback. Processing resumes polling, and other states open the existing outcome or history. Detail retrieval can persist lazy expiry. The number remains visible in the list and status details. It is omitted from the draft form.

If another tab takes the open slot, an otherwise valid create can return `409 ACCOUNT_OPEN_PROPOSAL`. The client offers My Applications. The account constraint is defined by [DATA](10-data-integrity-and-concurrency.md).

Home and My Applications can reuse the in-memory summaries. A successful mutation invalidates stale summaries. My Policies loads its own list on entry and uses an owner-scoped detail read for the selected policy. See [MyPolicies](../frontend/src/components/MyPolicies.tsx).

The [owner policy list](08-policy-issuance.md) is independent of application selection. It fetches contracts on entry and reuses the summaries on return from a detail view. See [My Policies](../frontend/src/components/MyPolicies.tsx).

Home and My Applications reuse loaded summaries while current. Mutations flag the list for refresh on return. A failed list request cannot establish that the open slot is available.

## Acceptance and traceability

- Given an account with no contracts, My Policies shows an empty state only after a successful empty response. Loading, retryable errors and unavailable details have distinct feedback. Leaving the screen or account cancels obsolete requests.
- Given successful issuance, the result stays visible with a My Policies action. The next visit fetches a fresh list. Returning from details reuses that visit's summaries. See [MyPolicies](../frontend/src/components/MyPolicies.tsx) and [policy reads](08-policy-issuance.md).
- Given a saved draft and browser reload, when its owner signs in, then Continue opens the same draft without reference entry.
- Given a list failure, when the home screen renders, then Start is unavailable and retry is offered.
- Given an overdue draft and an issued policy, when the owner opens My Applications, then the draft is shown as expired and the policy remains selectable. The list alone does not write expiry.

[App](../frontend/src/App.tsx), [MyApplications](../frontend/src/components/MyApplications.tsx), [ManageProposalService.list](../backend/src/main/java/com/insurance/onboarding/application/proposal/ManageProposalService.java), [ProposalWorkflowIntegrationTest](../backend/src/test/java/com/insurance/onboarding/integration/ProposalWorkflowIntegrationTest.java).
