# Policy issuance

**ID** POLICY · **Status** Implemented · **Dependencies** [AUTH](01-authentication-and-ownership.md), [OFFER](07-premium-and-offer.md), [LIFE](09-application-lifecycle.md), [DATA](10-data-integrity-and-concurrency.md)

## Purpose, scope and actors

The authenticated owner reviews a standard or conditional offer. An owned open offer is required for the first acceptance/rejection. Issuance occurs upon successful acceptance with no payment step. No downstream administration, real coverage or claims processing is implemented.

## Requirements and invariants

- **POLICY-FR-01** The system shall require explicit acceptance before issuing a policy and shall permit rejection of an eligible offer without issuance.
- **POLICY-FR-02** Acceptance shall atomically update offer/proposal, create a single policy and record acceptance and issuance history. Failure including response assembly shall roll back these changes.
- **POLICY-FR-03** Concurrent or repeated accepted requests shall not create duplicate policies. Replayed successful acceptance shall return the same policy.
- **POLICY-FR-04** The owner shall retrieve the issued policy and its frozen commercial terms via the application detail screen, including My Applications.
- **POLICY-FR-05** My Policies shall list all contracts owned through the signed-in account's proposals, ordered by issuance time descending, then policy number descending. Only persisted policies qualify. View Policy displays the declared policyholder name and the same issued terms as the application view.
- **POLICY-FR-06** Policy queries shall be read-only. They shall never issue, reprice, request inference, record decisions or imply active servicing.

The policy number uses `TL-YYYY-` and a positive PostgreSQL sequence padded to at least six digits. The year is the commencement year. Number uniqueness is enforced and sequence gaps are allowed after rollback. Commencement is the acceptance/issuance date in Asia/Kolkata, inclusive. Maturity is commencement plus term years, exclusive. Policyholder data comes from the applicant declaration. Coverage, entry age, loading, exclusions and installment amounts come from the accepted offer.

## Flow, contracts and errors

| Request | Contract |
| --- | --- |
| `POST /api/proposals/current/offer/acceptance` | JWT, selected reference and JSON `{"termsAccepted":true}`. An exact Boolean true is required. Unknown/duplicate keys, trailing JSON, wrong types and bodies above 1,024 Java string units are rejected. `200 ProposalView` includes POLICY_ISSUED and policy, with no actionable offer. Invalid consent/body `400`, wrong media type `415`, wrong owner/unknown `404`, competing state `409`. |
| `POST /api/proposals/current/offer/rejection` | JWT and reference, no body required. `200 ProposalView` reports OFFER_REJECTED. Repeated successful rejection is idempotent. Rejection after issuance conflicts. |
| `GET /api/proposals/current` | Select through My Applications and retrieve the persisted policy when issued. |
| `GET /api/policies` | Authenticated no-store `200` summary array (possibly `[]`). No application header or applicant data. |
| `GET /api/policies/{policyNumber}` | Authenticated no-store `200 {policyholderName, policy}`. The policy uses the existing applicant projection. Unowned, malformed and unknown numbers return the same `404 POLICY_NOT_FOUND`. |

A row lock serializes acceptance, rejection and withdrawal against one proposal. A retry after a lost success response can read the policy already issued by the first request.

Each list item contains `{policyNumber, sumAssured, policyTerm, annualPremium, paymentFrequency, commencementDate}`. Fetching terms uses the proposal owner and policy number in the same query. The snapshot includes dates, cover, entry age, premium breakdown, payment schedule and exclusions.

## Acceptance and traceability

- Given an open offer, when the owner accepts twice, then both responses contain the same policy number and one issuance/history event remains.
- Given acceptance with an injected failure during applicant response assembly, when the operation returns an error, then no policy or committed acceptance is observable.
- Given a rejected offer, when the owner retrieves it again, then the closed state appears without a policy.
- Given two accounts and issued contracts, each list returns only its own policies. For the owner, detail matches the stored premium, installment schedule and exclusions. Repeated reads preserve the single issuance and history. See [PolicyController](../backend/src/main/java/com/insurance/onboarding/presentation/policy/PolicyController.java) and [query service](../backend/src/main/java/com/insurance/onboarding/application/view/ApplicantPolicyQueryService.java).

[Offer response API](../docs/api.md), [AcceptInsuranceOfferService](../backend/src/main/java/com/insurance/onboarding/application/offer/AcceptInsuranceOfferService.java), [PolicyPeriod](../backend/src/main/java/com/insurance/onboarding/domain/policy/PolicyPeriod.java), [OfferAndPolicyIntegrationTest](../backend/src/test/java/com/insurance/onboarding/integration/OfferAndPolicyIntegrationTest.java), [concurrency tests](../backend/src/test/java/com/insurance/onboarding/integration/ApplicationConcurrencyIntegrationTest.java) and [HTTP parser tests](../backend/src/test/java/com/insurance/onboarding/presentation/proposal/ApplicantApiContractTest.java).
