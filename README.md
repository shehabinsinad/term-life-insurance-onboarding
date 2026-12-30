# Term Life Insurance Onboarding

An applicant portal for term life insurance, from the first saved draft to an issued policy. An applicant can correct validation errors, review a priced offer with its exclusions and payment schedule, and accept or decline the terms. Applications that need human review stop at referral.

**[Feature specifications](specs/README.md)** connect business rules to the workflow, source files and representative checks. For a short example, follow [eligibility](specs/04-business-validation.md), [underwriting](specs/05-underwriting-workflow.md) and [issuance](specs/08-policy-issuance.md).

## Applicant portal

<table>
  <tr>
    <td align="center" width="50%">
      <a href="docs/screenshots/01-login.png"><img src="docs/screenshots/previews/01-login.png" alt="Aster Life sign-in form" width="420"></a><br>
      <strong>Sign in</strong>
    </td>
    <td align="center" width="50%">
      <a href="docs/screenshots/02-home.png"><img src="docs/screenshots/previews/02-home.png" alt="Home with application and policy navigation" width="420"></a><br>
      <strong>Applicant home</strong>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <a href="docs/screenshots/03-proposal-form.png"><img src="docs/screenshots/previews/03-proposal-form.png" alt="Health questions in the proposal form" width="420"></a><br>
      <strong>Health declarations</strong>
    </td>
    <td align="center" width="50%">
      <a href="docs/screenshots/05-my-policies.png"><img src="docs/screenshots/previews/05-my-policies.png" alt="Two issued policies with links to their terms" width="420"></a><br>
      <strong>My Policies</strong>
    </td>
  </tr>
</table>

[View the complete Policy issued screenshot](docs/screenshots/04-issued-policy.png)

- Register or sign in. Start a proposal or continue the one open application allowed per account.
- Save an incomplete draft, complete eight sections and submit. **My Applications** keeps the entire history, including issued applications.
- Review the outcome. Java checks mandatory declarations before requesting a risk estimate, then applies decision rules, premium loading and exclusions.
- Accept an eligible offer to issue a policy in one database transaction. **My Policies** lists the account’s contracts and displays the original terms read-only.

## Architecture

```mermaid
flowchart LR
    UI["React + TypeScript"] -->|"JSON / Bearer JWT"| API["Spring Boot · Java 21"]
    API -->|"JPA / JDBC"| DB[(PostgreSQL)]
    API -->|"Risk features"| ML["FastAPI · Python"]
    ML -->|"Score and factors"| API
    ML --> RF["Random Forest · rf-v3"]
```

## Run locally

Use synthetic data and a fresh PostgreSQL database. The frozen [model package](ml-service/README.md) is a separate download required for local predictions. Start each component from the repository root in a separate terminal after completing its setup.

| Component | Preparation | Start |
| --- | --- | --- |
| [Risk service](ml-service/README.md) | Python 3.15.2, pinned dependencies and verified model | From `ml-service` in its virtual environment, `python -m uvicorn app.main:app --host 127.0.0.1 --port 8000` |
| [Backend](backend/README.md) | JDK 21, PostgreSQL, `DB_PASSWORD` and `AUTH_JWT_SECRET` | From `backend`, `./mvnw spring-boot:run` or `.\mvnw.cmd spring-boot:run` on Windows |
| [Frontend](frontend/README.md) | Node.js 22.13+ on the 22 line, npm | From `frontend`, `npm ci` then `npm run dev` |

Open [the local portal](http://localhost:5173). The Java service owns insurance decisions and pricing. The model approximates synthetic labels. Neither the estimates nor premiums have actuarial validation. This educational prototype issues demonstration contracts without collecting payments or providing live insurance.

[Architecture and data](docs/architecture.md) · [API](docs/api.md) · [Testing](docs/testing.md) · [Model evidence](ml-service/README.md#model-evidence)

Documentation and repository preparation were AI-assisted.
