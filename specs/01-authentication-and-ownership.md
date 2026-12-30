# Authentication and ownership

**ID** AUTH · **Status** Implemented · **Dependencies** [ACCESS](02-application-access.md), [DATA](10-data-integrity-and-concurrency.md)

## Purpose, scope and actors

A visitor can register or sign in. An authenticated account can operate only on its own records. Staff roles, verification of third-party consent/identity, MFA/OTP, email verification, password recovery, refresh tokens and server-side token revocation are outside scope.

## Requirements and rules

- **AUTH-FR-01** The system shall validate registration inputs, persist a BCrypt password hash, and enforce unique normalized account email.
- **AUTH-FR-02** Successful registration and login shall return a signed access token and account ID/name. Invalid credentials shall receive generic feedback.
- **AUTH-FR-03** Applicant APIs shall require a valid bearer JWT. Proposal details and mutations shall require that the JWT subject owns the selected record.
- **AUTH-FR-04** Logout shall discard the local session, abort associated requests and clear account-specific screens, including any policy list or contract. The same tab may restore a valid session on refresh.
- **AUTH-FR-05** Policy reads shall use the JWT subject and the issuing proposal's owner. A policy number, applicant email or client-supplied user ID cannot grant access.

Names are trimmed, nonempty, at most 150 Java string units, and exclude control characters. Account email is trimmed and lowercased, must match the implemented syntax, and is at most 254 characters. Registration password minimum is 8 Java string units and maximum 72 UTF-8 bytes. Blank and NUL input are rejected. JWTs use HS256, issuer `term-life-onboarding`, canonical UUID subject and a required expiration. Issued tokens last one hour and the decoder validates signature, issuer, timestamps and subject. Deployment supplies a Base64 key of at least 32 bytes.

## Flow, contract and errors

| Request | Contract |
| --- | --- |
| `POST /api/auth/register` | `fullName`, `email`, `password` → `201` with `{token,user:{id,fullName}}`. Invalid input `400`, duplicate email `409 EMAIL_ALREADY_REGISTERED`. Registration signs the user in. |
| `POST /api/auth/login` | `email`, `password` → same shape with `200`. Malformed body `400`, invalid credentials `401 INVALID_CREDENTIALS`. |
| Protected proposal APIs | Invalid/missing bearer token `401`. A supplied unknown or unowned detail/mutation reference yields generic `404 PROPOSAL_NOT_FOUND`. |
| [Policy reads](08-policy-issuance.md) | Missing/invalid token → `401`. Unknown, malformed and other accounts' policy numbers → the same `404 POLICY_NOT_FOUND`. No reference header required. |

The browser retains the session in tab-scoped `sessionStorage` when available. Policy summaries and contracts stay in component memory only. An already issued token remains valid until expiry if otherwise valid, even after local logout.

A missing application selection header on a route that requires it returns `400 MISSING_REQUEST_HEADER`. An unknown reference and a different account’s reference are indistinguishable after selection. See [HTTP errors](../docs/api.md).

## Acceptance and traceability

- Given a registered email, when another registration differs only in case or outer whitespace, then it receives `409` and no second account is added.
- Given a valid reference and a token for a different account, when the caller reads or mutates the application, then both requests receive `404` without disclosure or changes.
- Given a request from a former account, when it completes after logout or account switching, then it shall not populate the new session.

[AuthService](../backend/src/main/java/com/insurance/onboarding/application/auth/AuthService.java), [SecurityConfiguration](../backend/src/main/java/com/insurance/onboarding/infrastructure/security/SecurityConfiguration.java), [ProposalAccessService](../backend/src/main/java/com/insurance/onboarding/application/proposal/ProposalAccessService.java), [AuthOwnershipIntegrationTest](../backend/src/test/java/com/insurance/onboarding/integration/AuthOwnershipIntegrationTest.java).
