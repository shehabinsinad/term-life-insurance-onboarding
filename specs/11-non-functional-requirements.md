# Non-functional requirements

**ID** NFR · **Status** Implemented · **Dependencies** [AUTH](01-authentication-and-ownership.md), [ACCESS](02-application-access.md), [UW](05-underwriting-workflow.md), [DATA](10-data-integrity-and-concurrency.md)

## Purpose, scope and actors

Owners, developers and maintainers need a predictable prototype, reproducible startup and meaningful diagnostics. No SLA, capacity guarantee, certification or production approval is implied.

## Requirements and constraints

- **NFR-FR-01** Applicant APIs shall enforce bearer authentication and ownership, apply no-store response controls and omit internal underwriting evidence from applicant projections.
- **NFR-FR-02** The browser shall show loading, validation, error and result states in the responsive flow and preserve the existing screen/step navigation and unsaved-change safeguards.
- **NFR-FR-03** Slow, unusable or unavailable ML shall take the pending path under [UW](05-underwriting-workflow.md) without holding the proposal write transaction through the network exchange.
- **NFR-FR-04** Diagnostics shall report stage, outcome or timing without logging passwords, JWTs, raw applicant payloads or withdrawal text. Applicant error responses shall omit technical exception detail.
- **NFR-FR-05** Application updates shall use versioned Flyway migrations and the consistency boundaries in [DATA](10-data-integrity-and-concurrency.md). Regression verification shall use synthetic data and a guarded test database.

## Operational behavior and errors

Vite proxies same-origin browser `/api` requests to the Spring port in development. The default ports are 5173 for Vite, 8080 for Java, 5432 for PostgreSQL and 8000 for local FastAPI. Spring needs a configured database and signing secret. The frozen model package is delivered separately from Git. Python runtime does not train at startup. The Java-to-ML connection and response limits are in [ML](06-ml-risk-assessment.md). No shared-origin production hosting, TLS termination, rate limiting, distributed queue, backups or monitoring SLA is specified by this baseline.

The browser polls while VALIDATED or UNDER_UNDERWRITING at a nominal two-second interval, with a ten-second request deadline and pause after three consecutive failures. Manual refresh remains available. Polling does not rerun ML. The default Java executor uses one worker and a queue of 20. Recovery behavior is defined in [UW](05-underwriting-workflow.md). Java and Python log diagnostic stages. Python logs the bounded score and response duration for predictions. Applicant views filter raw scores and numeric contributions. These defaults and observations are not throughput or latency targets.

Keep the existing layer split: domain rules, transactional use cases, HTTP and persistence adapters, frontend UI and a separate ML boundary. Maintain checks through the [test strategy](../docs/testing.md), without implying each UX behavior has permanent browser coverage.

## Acceptance and traceability

- Given a backend/ML failure, when the owner observes the result, then the message remains generic while diagnostic logs preserve the operational outcome.
- Given repeated polling failures while processing, when the configured failure count is reached, then polling pauses and a manual refresh control remains available.
- Given a narrow viewport, when the owner opens Home, My Applications, My Policies, a contract or the proposal form, primary actions, terms and validation feedback remain usable without horizontal scrolling.

[Java configuration](../backend/src/main/resources/application.properties), [polling hook](../frontend/src/hooks/useUnderwritingPolling.ts), [Vite proxy](../frontend/vite.config.ts), [ML endpoint](../ml-service/app/main.py), [operating limits](../docs/architecture.md#operations-and-limits), [ML API failures](../ml-service/tests/test_prediction_api.py). Poll timing and settings are verified by source inspection.
