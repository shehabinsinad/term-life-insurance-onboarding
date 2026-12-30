# Architecture and design decisions

## Scope

The system simulates onboarding for one term life product. A registered user owns the application. The person declared in the proposal becomes the named policyholder on issuance and may differ from the user. The system does not establish third-party consent, identity, insurable interest or a legal insurance relationship. Use synthetic records.

[Account access](../specs/02-application-access.md) governs selection, [validation](../specs/04-business-validation.md) governs eligibility and [lifecycle](../specs/09-application-lifecycle.md) governs transitions. The following design notes explain implementation trade-offs. They summarize current behavior and engineering rationale. They make no claim about development chronology.

## One transactional application and a prediction boundary

- The React portal uses screen state, form section components and a shared Fetch client. The Vite proxy keeps development calls on one browser origin. Polling lets an applicant leave and resume without keeping a streaming connection open. Each status refresh costs an authorized detail read.
- Spring MVC binds JSON to commands. Security verifies the JWT. The use case takes the subject from the principal and checks ownership before working with the aggregate. Application references select proposals without granting access. Lists use scoped projections. The backend remains the authority even if the UI is stale.
- Java packages separate domain rules, application orchestration, presentation and infrastructure. The domain contains Proposal, UnderwritingCase, InsuranceOffer and Policy. Value objects such as Money and PolicyPeriod validate amounts or dates. Application services coordinate repositories, history and transactions. Infrastructure maps the domain to JPA or JDBC and implements the external risk gateway.
- The single Spring deployment keeps multi-record operations inside one PostgreSQL transaction. Spring annotations in application services tie orchestration to the framework. A separate FastAPI process keeps scikit-learn packaging in Python, at the cost of a network and runtime compatibility boundary.

## Proposal journey

```mermaid
flowchart TD
    Entry[Draft or direct submission] --> Check{Business validation}
    Check -->|Invalid| Fix[Saved errors]
    Fix -->|Reopen| Draft[Editable draft]
    Draft --> Check
    Check -->|Valid| Work[Claim assessment]
    Work -->|Mandatory declaration| Review[Referral]
    Work -->|Otherwise| ML[Request risk evidence]
    ML -->|Technical failure| Pending[Pending]
    ML -->|High or very high| Review
    ML -->|Eligible| Offer[Standard or conditional offer]
    Offer -->|Reject| Closed[Offer rejected]
    Offer -->|Accept terms| Issue[Policy issued]
    Issue --> History[My Applications]
    Issue --> Contracts[My Policies]
```

This diagram follows saved outcomes. Unrepresentable data can fail before persistence. Withdrawal and draft inactivity expiry follow the [state table](../specs/09-application-lifecycle.md). Invalid, referred and pending applications still occupy the open slot. The client can withdraw an eligible open record. A technical pending result has no applicant retry command.

## Underwriting transactions

```mermaid
sequenceDiagram
    participant A as Applicant
    participant J as Spring API
    participant DB as PostgreSQL
    participant W as Java worker
    participant ML as FastAPI
    A->>J: Submit proposal
    J->>DB: Save proposal and history in one transaction
    DB-->>J: Commit successful validation
    J-)W: After-commit dispatch
    J-->>A: Submission receipt
    W->>DB: Lock proposal, claim attempt and commit
    alt Mandatory medical declaration
        W->>W: Refer without prediction
    else Eligible for automated assessment
        W->>ML: POST /predict outside write transaction
        ML-->>W: Prediction evidence or failure
        W->>W: Check evidence, decide and price if eligible
    end
    W->>DB: Lock again, verify attempt and commit outcome
    A->>J: Read current application
    J-->>A: Latest committed applicant view
```

The HTTP response and worker race after commit. A first read may already show the result. [The after-commit listener](../backend/src/main/java/com/insurance/onboarding/infrastructure/underwriting/ProposalValidatedEventListener.java) avoids dispatch on rollback. The executor is process-local. A database scan can redispatch abandoned validated work and mark interrupted attempts pending. It cannot guarantee durable delivery of each in-memory event. [Claim and completion](../backend/src/main/java/com/insurance/onboarding/application/underwriting/UnderwritingStateService.java) check current state under lock so a stale response cannot undo withdrawal. An unavailable predictor cannot manufacture an offer. See [recovery thresholds](../specs/05-underwriting-workflow.md).

[Java’s decision table and premium formula](../specs/07-premium-and-offer.md) determine which applications receive an offer. An exclusion alone can require terms even at low risk. The final installment absorbs rounding differences. [Acceptance](../backend/src/main/java/com/insurance/onboarding/application/offer/AcceptInsuranceOfferService.java) freezes the issued policy from the agreed offer. Proposal state, offer state, issuance and their history must commit together. Repeated successful acceptance retrieves the existing result. Competing operations serialize on the proposal. The unique constraints still apply if an application check races.

## Database

```mermaid
erDiagram
    app_users ||--o{ proposals : owns
    proposals ||--o{ decision_history : records
    proposals ||--o| underwriting_cases : has
    proposals ||--o| insurance_offers : receives
    proposals ||--o| policies : produces
    insurance_offers ||--o| policies : supplies
```

See [schema and invariants](../specs/10-data-integrity-and-concurrency.md) and the [ten SQL migrations](../backend/src/main/resources/db/migration/). Flyway's schema history tracks applied versions separately. The diagram shows physical foreign keys, including the policy link to the offer for that same proposal.

- Typed columns carry ownership, status, amounts used by queries, identifiers, lifecycle dates and concurrency versions. The partial unique index on the owner prevents two open proposals even if two create requests both observe an empty slot. V10 removed cross-account contact uniqueness. Registration email uniqueness remains.
- Decision history contains event-specific JSONB. Case evidence, offer terms and the issued contract use snapshots to keep nested data together. JSONB eases storing schedules and exclusions but requires compatibility checks for changing document shapes. The timeline filters private evidence before rendering.
- Proposal row locks protect competing lifecycle commands. Optimistic versions catch stale writes. Identity and sequence values can have gaps after rollback. Issuance does not promise gapless numbering.
- My Applications keeps every issued proposal. [My Policies queries](../backend/src/main/java/com/insurance/onboarding/infrastructure/persistence/policy/PolicyJpaRepository.java) join policies to owner-scoped proposals, project summary values from frozen terms and fetch one detailed contract on demand. Reads do not reprice, allocate numbers or append history.

## Questionnaire guidance

The [four contextual prompts](../frontend/src/constants/questionnaireGuidance.ts) explain prior diagnoses (including treated or controlled conditions), a practitioner’s diagnosis of current terminal illness, hazardous hobbies and high-risk travel. An example illness alone cannot settle whether it is terminal. Examples of hazardous hobbies include parachuting and motorsport. These examples add no independent pricing fields.

The travel question covers current or planned travel. The prototype freezes its destination examples at 2026-12-19 using the overall “Do not travel” list linked in the configuration. The list makes the question answerable without a live external lookup. It needs periodic review. Java and the model receive the declaration, without destination-specific scoring. Boolean declarations omit timing, severity and frequency. Product limits on age, BMI and other measurements can exclude legitimate applicants. Treat these as demonstration assumptions.

## Operations and limits

Spring logs dispatch, claim, result and recovery stages. FastAPI logs startup, elapsed prediction time and the risk score. Treat diagnostic output as sensitive. Restrict log access. Keep credentials and applicant data out of shared logs and use synthetic inputs. PostgreSQL history provides durable decision evidence separate from console diagnostics.

The session token is readable by same-origin scripts. Local logout does not revoke signed tokens. Production use would need hardened hosting and secret management, identity and consent controls, review of sensitive data retention, rate limits, durable operational supervision and load testing. The single worker, bounded queue, serial inference and unpaginated histories constrain capacity. No throughput guarantee is established.

There is no staff decision portal, premium collection, renewal or claims workflow. Pricing and medical criteria require insurer, regulatory and actuarial review. The [synthetic model evidence](../ml-service/README.md#model-evidence) measures agreement with a constructed teacher.
