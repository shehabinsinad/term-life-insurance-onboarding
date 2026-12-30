# Feature specifications

These requirements describe the implemented applicant portal. Start with the screen or outcome you want to change. Each specification defines behavior, examples of acceptance and links to the code or checks that help verify it. The examples include manual scenarios. A source link or requirement ID alone gives no coverage guarantee.

| Feature | What to verify |
| --- | --- |
| [00 · System overview](00-system-overview.md) | Boundaries, terminology and prototype limits |
| [01 · Authentication and ownership](01-authentication-and-ownership.md) | Registration, sign-in, token lifetime and owner checks |
| [02 · Application access](02-application-access.md) | Home, Start or Continue, My Applications and My Policies |
| [03 · Proposal intake](03-proposal-intake.md) | Form, declarations, input formats and draft storage |
| [04 · Business validation](04-business-validation.md) | Eligibility, invalid submissions and correction |
| [05 · Underwriting workflow](05-underwriting-workflow.md) | Mandatory referral, asynchronous work and recovery |
| [06 · ML risk assessment](06-ml-risk-assessment.md) | Feature contract, score validation and synthetic evidence |
| [07 · Premium and offer](07-premium-and-offer.md) | Bands, loading, exclusions, pricing and installments |
| [08 · Policy issuance](08-policy-issuance.md) | Consent, rejection, issuance and owner-only contract retrieval |
| [09 · Application lifecycle](09-application-lifecycle.md) | Open states, expiry, withdrawal and history |
| [10 · Data integrity and concurrency](10-data-integrity-and-concurrency.md) | Flyway, locking, unique constraints and rollback |
| [11 · Non-functional requirements](11-non-functional-requirements.md) | Access, logging, failure behavior and operating limits |

## Example change

A proposed change to the referral cutoff starts in **07**. Read **05** for the mandatory medical bypass and **06** for the score contract. Check the decision tests on both sides of the cutoff and verify that a referral cannot create an offer. Check **08** before changing what an existing contract displays. Issued terms are frozen.

Keep rule IDs stable. Update the feature and observable acceptance criteria first, review affected services and contracts, then implement and [verify](../docs/testing.md) the smallest change. Update dependent specs and technical guides in the same review. Product thresholds are illustrative. See [architecture](../docs/architecture.md) and the [API map](../docs/api.md) for the implementation context.
