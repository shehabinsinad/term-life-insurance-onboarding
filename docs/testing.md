# Verification guide

Use synthetic profiles and a new disposable PostgreSQL instance. Run commands from each component directory. The feature specs identify representative tests and manual expectations. They are a review aid, without a claim of exhaustive automation.

## Java and PostgreSQL

[The test profile](../backend/src/test/resources/application-test.properties) assumes `localhost:5432/term_life_onboarding_test`. [Cleanup](../backend/src/test/java/com/insurance/onboarding/integration/support/TestDatabaseCleaner.java) checks the database name and deletes business rows. Use an empty test cluster with a dedicated role restricted to this database. A matching database name alone cannot prove isolation. Never reuse a shared database or supply production credentials.

In a fresh PostgreSQL instance, use psql as an administrator:

```sql
CREATE ROLE onboarding_checks LOGIN;
\password onboarding_checks
CREATE DATABASE term_life_onboarding_test OWNER onboarding_checks;
```

**Bash**, in a new terminal in `backend/`:

```bash
export TEST_DB_USERNAME=onboarding_checks
read -rs -p 'Disposable test DB password: ' TEST_DB_PASSWORD
export TEST_DB_PASSWORD
./mvnw clean verify
```

**PowerShell**, from the same directory:

```powershell
$env:TEST_DB_USERNAME = 'onboarding_checks'
$env:TEST_DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Disposable test DB password' -AsSecureString)).Password
.\mvnw.cmd clean verify
```

For a fresh **dedicated** local cluster on another port, set `SPRING_DATASOURCE_URL` in the test terminal only, for example `jdbc:postgresql://127.0.0.1:55432/term_life_onboarding_test`. Check the port, role and catalog before running Maven. Clear unrelated Spring and Flyway overrides. Use a disposable role that can access only that cluster. Use the same commands above, with the URL set before verification. The test output is under `target/surefire-reports/`.

| Behavior | Where to start |
| --- | --- |
| Eligibility, accumulated errors and state changes | [Business validation](../backend/src/test/java/com/insurance/onboarding/application/proposal/ProposalBusinessValidationTest.java), [lifecycle](../backend/src/test/java/com/insurance/onboarding/domain/proposal/ProposalLifecycleTest.java) |
| Login and owner isolation | [Two-account checks](../backend/src/test/java/com/insurance/onboarding/integration/AuthOwnershipIntegrationTest.java), [controller contracts](../backend/src/test/java/com/insurance/onboarding/presentation/proposal/ApplicantApiContractTest.java) |
| Draft updates, expiry and open slots | [Workflow](../backend/src/test/java/com/insurance/onboarding/integration/ProposalWorkflowIntegrationTest.java), [competing requests](../backend/src/test/java/com/insurance/onboarding/integration/ApplicationConcurrencyIntegrationTest.java) |
| Dispatch, late results and recovery | [Assessment](../backend/src/test/java/com/insurance/onboarding/integration/UnderwritingWorkflowIntegrationTest.java), [abandoned work](../backend/src/test/java/com/insurance/onboarding/integration/UnderwritingRecoveryIntegrationTest.java) |
| Prediction contract and failures | [Java adapter](../backend/src/test/java/com/insurance/onboarding/infrastructure/ml/MlAdapterContractTest.java), [Python tests](../ml-service/tests/) |
| Loading, rounding and installment balancing | [Premium tests](../backend/src/test/java/com/insurance/onboarding/domain/pricing/PremiumCalculationTest.java) |
| Consent, snapshot reads, My Policies and rollback | [Offer and policy checks](../backend/src/test/java/com/insurance/onboarding/integration/OfferAndPolicyIntegrationTest.java), [concurrency](../backend/src/test/java/com/insurance/onboarding/integration/ApplicationConcurrencyIntegrationTest.java) |

## Model and service boundary

From `ml-service/`, use the [matching virtual environment](../ml-service/README.md). The ordinary suite uses a temporary test fixture. The release check requires the trusted frozen package. No release training is necessary.

```sh
python -m pip install -r requirements-dev.txt
python -m pip check
python -m pytest -q
python -m app.verify_runtime
```

Set `RUN_RF_V3_RELEASE_TEST=true` for the opt-in package check before running pytest. Start the configured FastAPI service. In `backend/` use `RUN_ML_LIVE_TESTS=true` and optionally `ML_BASE_URL=http://127.0.0.1:8000` to run the three HTTP checks with `./mvnw -Dtest=PythonMlLiveSmokeTest test`. For either switch, use `export NAME=true` in Bash or `$env:NAME='true'` in PowerShell. Integration fixtures substitute controlled predictions so live adapter tests complement the database scenarios.

## Portal walkthrough

From `frontend/` run `npm ci`, `npm run lint` and `npm run build`. There is no permanent browser test command. For a manual check, start [the stack](../README.md#run-locally) against a separate synthetic demo database.

1. Register a synthetic account, check both lists are empty, then save an incomplete draft. Reload the tab and continue the draft. Verify a second tab cannot persist another open proposal.
2. Submit a structurally valid proposal that violates the financial limit. Reopen the invalid version, correct it and submit. Verify that the previous attempt remains in history.
3. Inspect the recorded decision. An eligible offer shows premiums, terms and consent. A referral or pending case has no offer. Use the [pricing examples](../specs/07-premium-and-offer.md) to check displayed amounts independently.
4. On an eligible offer, consent and accept. Check that the same issuance appears in My Applications and My Policies. Compare holder, dates, payment amounts and exclusions. Verify Back to My Policies and open another issued contract when available.
5. Sign out and register a different synthetic account. Confirm an empty policy list and a generic 404 for the first owner's policy number with the second account's authentication. Never copy bearer tokens into shared screenshots or logs.

A successful build checks compilation and bundling. Runtime browser, accessibility, multi-tab, crash and capacity scenarios require separate evidence.
