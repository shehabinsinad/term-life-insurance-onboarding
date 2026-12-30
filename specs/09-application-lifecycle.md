# Application lifecycle

**ID** LIFE · **Status** Implemented · **Dependencies** [ACCESS](02-application-access.md), [UW](05-underwriting-workflow.md), [POLICY](08-policy-issuance.md)

## Purpose, scope and actors

An owner can act only on a proposal in an eligible state. Service transactions coordinate aggregate transitions and decision history. Manual underwriting decisions and offer expiry remain outside scope.

## Requirements and invariants

- **LIFE-FR-01** The system shall constrain transitions to the domain lifecycle and treat all nonterminal states as open for the account.
- **LIFE-FR-02** An inactive draft shall expire at or after 30 days from its last update. The list shall project expiry without a write. Detail retrieval or replacement creation can commit it and record history.
- **LIFE-FR-03** Withdrawal shall require a valid reason and close the proposal and applicable open offer atomically.
- **LIFE-FR-04** The system shall record lifecycle decisions and evidence and expose only approved event types and timestamps to applicants.

| Status | Permitted successor(s) and applicant behavior |
| --- | --- |
| DRAFT | SUBMITTED, WITHDRAWN, EXPIRED. Edit, save, submit or withdraw before expiry. |
| SUBMITTED | INVALID or VALIDATED. Transient in the submission transaction. |
| INVALID | DRAFT by correction or WITHDRAWN. View errors and correct or withdraw. |
| VALIDATED | UNDER_UNDERWRITING or WITHDRAWN. View, poll or withdraw. |
| UNDER_UNDERWRITING | ACCEPTED, ACCEPTED_WITH_TERMS, REFERRED_TO_UNDERWRITER, PENDING or WITHDRAWN. View, poll or withdraw. |
| PENDING | UNDER_UNDERWRITING or WITHDRAWN in the domain. Current processing has no automatic re-inference or applicant restart command. View or withdraw. |
| ACCEPTED / ACCEPTED_WITH_TERMS | OFFER_ACCEPTED, OFFER_REJECTED or WITHDRAWN. Review, respond or withdraw. |
| REFERRED_TO_UNDERWRITER | WITHDRAWN. View or withdraw. |
| OFFER_ACCEPTED | POLICY_ISSUED. Transient inside successful acceptance/issuance. |
| POLICY_ISSUED, OFFER_REJECTED, WITHDRAWN, EXPIRED | No successors. All remain selectable in My Applications. Only a committed issued contract appears separately in My Policies. Viewing it causes no transition. |

Successful update extends draft validity. Viewing a still-valid draft does not. A domain transition does not imply a separately committed state or exposed API operation.

## Flow, contract and errors

`POST /api/proposals/current/withdrawal` takes bearer token, reference and a JSON reason. Codes: `NO_LONGER_NEEDED`, `PREMIUM_TOO_EXPENSIVE`, `CHOSEN_ANOTHER_PROVIDER`, `RECONSIDER_DETAILS`, `APPLY_LATER` and `OTHER`. Premium reason requires an open offer. OTHER requires nonblank, trimmed single-line text up to 200 UTF-16 code units without ISO control characters. Only OTHER permits additional text. Success gives `200` with WITHDRAWN. Bad input, unowned reference and invalid state give `400`, `404` and `409`, respectively. History retains reason privately. Older reasonless rows remain readable. The applicant timeline does not include internal evidence, timestamps for hidden attempts or withdrawal text.

## Acceptance and traceability

- Given a draft at the inactivity cutoff, when it is retrieved, then EXPIRED and one expiry event are persisted across repeat retrieval.
- Given an open offer, when the owner validly withdraws, then proposal and offer close together and history shows withdrawal without reason text.
- Given a terminal application, when a lifecycle-changing request conflicts with that state, then it cannot reopen or mutate the record. [POLICY](08-policy-issuance.md) defines idempotent responses.

[ProposalStatus](../backend/src/main/java/com/insurance/onboarding/domain/proposal/ProposalStatus.java), [WithdrawProposalCommand](../backend/src/main/java/com/insurance/onboarding/application/proposal/WithdrawProposalCommand.java), [history visibility](../backend/src/main/java/com/insurance/onboarding/application/history/ApplicantHistoryVisibilityPolicy.java), [lifecycle tests](../backend/src/test/java/com/insurance/onboarding/domain/proposal/ProposalLifecycleTest.java), [withdrawal integration tests](../backend/src/test/java/com/insurance/onboarding/integration/OfferAndPolicyIntegrationTest.java).
