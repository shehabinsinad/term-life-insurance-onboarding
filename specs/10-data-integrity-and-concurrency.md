# Data integrity and concurrency

**ID** DATA · **Status** Implemented · **Dependencies** [AUTH](01-authentication-and-ownership.md), [LIFE](09-application-lifecycle.md), [UW](05-underwriting-workflow.md), [POLICY](08-policy-issuance.md)

## Purpose, scope and actors

PostgreSQL protects ownership, unique identifiers and agreement between related business records. Java services, workers and authorized requests operate within transaction boundaries. The baseline does not promise globally serializable execution.

## Requirements and invariants

- **DATA-FR-01** Each proposal shall have a valid account owner, unique application number and at most one open proposal per owner. Historical proposals shall remain selectable by the owner.
- **DATA-FR-02** Different accounts shall be able to persist identical applicant details. Normalized **account** email remains unique.
- **DATA-FR-03** Competing proposal, underwriting and offer operations shall use committed state and shall not overwrite a newer outcome or create contradictory rows.
- **DATA-FR-04** Write sets for submission/history, underwriting completion/offer/history and acceptance/issuance shall roll back as units when a required write fails. V10 shall preserve existing records. V9 requires an empty proposals table when introducing non-null ownership without a backfill.

| Table | Identifiers and relationships |
| --- | --- |
| `app_users` | UUID primary key, unique normalized email and BCrypt hash. One owner can have many proposals. |
| `proposals` | UUID primary key, non-null owner FK, unique application reference, declared details, status, timestamps and version. V9's `uq_open_proposal_owner` applies to all statuses except POLICY_ISSUED, OFFER_REJECTED, WITHDRAWN and EXPIRED. |
| `underwriting_cases` | Primary key/FK on proposal ID, at most one case, attempt/state evidence and version. |
| `decision_history` | Generated identity, proposal FK, event type, time and JSONB details. Multiple rows per proposal, with a filtered applicant view. |
| `insurance_offers` | UUID primary key, unique proposal FK, terms JSONB and version. |
| `policies` | UUID primary key, unique policy number, proposal and offer. Composite offer/proposal FK prevents cross-linking. Stores frozen policyholder/terms data. Policy numbers use `policy_number_seq`. |

**Flyway.** V1 creates proposals and historical credentials. V2 adds declarations, and V3 adds the two applicant-identity indexes. V4 adds structured risk fields, V5 adds history and V6 adds underwriting cases. V7 adds offers and V8 adds policies and sequence. V9 adds accounts, ownership, ordinary reference and the one-open index and drops credentials. [V10](../backend/src/main/resources/db/migration/V10__remove_applicant_identity_uniqueness.sql) drops `uq_open_proposal_email_identity` and `uq_open_proposal_phone_identity` without deleting rows or modifying applied migrations. `normalized_name` remains populated. The global applicant-duplicate advisory lock is retired.

## Flow, transaction boundaries and errors

Both [policy queries](../backend/src/main/java/com/insurance/onboarding/infrastructure/persistence/policy/PolicyJpaRepository.java) join the contract's proposal to enforce `proposals.owner_user_id`. The list projects frozen commercial fields from V8 terms; the detail restores one snapshot. Both run in read-only transactions without the issuance lock, number allocation or history writes.

Create checks the owner's open slot. If an existing draft has expired it is locked, expired and flushed in the create transaction before insertion. When simultaneous requests both see no row, the owner index remains the final guard and a conflict produces `409 ACCOUNT_OPEN_PROPOSAL`. Proposal-specific lifecycle operations lock the owned row before deciding. JPA optimistic versions protect proposals, underwriting cases and offers against stale writes. Claim, compute and finalization boundaries are in [UW](05-underwriting-workflow.md). Policy issuance is in [POLICY](08-policy-issuance.md). A policy number allocation may leave a sequence gap on rollback.

## Acceptance and traceability

- Given two concurrent creation requests for one owner, when both reach persistence, then only one open row commits and the other request gets `409`.
- Given the same applicant details and different accounts, when both submit concurrently, then both applications can commit with different references.
- Given a failure writing offer or policy history, when the transaction rolls back, then related partial outcome rows are not left behind.

[Schema and constraints](../docs/architecture.md#database), [repository locks](../backend/src/main/java/com/insurance/onboarding/infrastructure/persistence/proposal/ProposalJpaRepository.java), [account guard](../backend/src/main/java/com/insurance/onboarding/application/proposal/OpenApplicationService.java), [concurrency regression](../backend/src/test/java/com/insurance/onboarding/integration/ApplicationConcurrencyIntegrationTest.java), [rollback regression](../backend/src/test/java/com/insurance/onboarding/integration/OfferAndPolicyIntegrationTest.java).
