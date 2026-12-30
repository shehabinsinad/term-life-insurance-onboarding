# System overview

**ID** SYS · **Status** Implemented · **Dependencies** [Feature index](README.md)

The educational prototype takes a synthetic term-life application from draft to validation, risk assessment, offer and policy issuance. My Applications preserves every outcome including issuance. My Policies displays only contracts issued through the owner’s proposals. One product is supported. Real coverage, payments, identity proofing, claims, renewals, notifications and a staff underwriting workbench are outside scope.

```mermaid
flowchart LR
    Owner[Account owner] --> UI[React and TypeScript]
    UI -->|Authenticated applicant API| Java[Spring Boot and Java 21]
    Java -->|JPA and Flyway| DB[(PostgreSQL)]
    Java -->|Approved risk features| ML[FastAPI and frozen rf-v3]
    ML -->|Score and factors| Java
```

| Concept | Meaning and owner |
| --- | --- |
| Account and applicant | The signed-in account owns records. The applicant is the life being assessed and can differ from the owner. |
| Proposal | `Proposal` owns applicant input and proposal state. Its application number selects the record inside ownership checks. |
| Underwriting | `UnderwritingCase` owns attempt and assessment evidence. Python estimates risk. Java decides the insurance outcome. |
| Offer | `InsuranceOffer` freezes proposed terms for explicit response. |
| Policy | `Policy` stores the issued contract snapshot. The applicant becomes the policyholder at issue. |

- **SYS-FR-01** The system shall let the signed-in owner draft, submit and follow a proposal through its applicable outcome.
- **SYS-FR-02** The system shall persist the business outcome before presenting its authoritative offer or issued policy.

**Flow and acceptance.** Sign in → Start or Continue → submit → validate → dispatch after commit → record outcome → accept or reject an offer when available. Given an eligible synthetic proposal producing an offer, when the owner accepts it and returns through My Applications, then the same committed policy shall be visible. See [validation](04-business-validation.md), [underwriting](05-underwriting-workflow.md) and [issuance](08-policy-issuance.md) for alternatives and evidence.

## Scope and interpretation

Java determines the outcome, exclusions and loading. Python supplies risk evidence. The account owner may apply for a different declared person. The applicant sees a filtered timeline and permitted qualitative factors. Issuance is simulated and policy retrieval is read-only. Only drafts have an inactivity deadline. There is no automated expiry of eligible offers.

**Traceability.** [System README](../README.md), [architecture and limits](../docs/architecture.md), [API](../docs/api.md), [verification](../docs/testing.md).
