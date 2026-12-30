# ML risk assessment

**ID** ML · **Status** Implemented · **Dependencies** [UW](05-underwriting-workflow.md), [VAL](04-business-validation.md), [OFFER](07-premium-and-offer.md)

## Purpose, scope and actors

Java's risk estimation gateway calls the internal FastAPI service for eligible cases. The model estimates a synthetic risk index. The score does not represent mortality, claim probability or production actuarial accuracy. Java applies the insurance decision.

## Requirements and rules

- **ML-FR-01** The gateway shall send only the schema 2.0 feature allowlist, without applicant identifiers, gender, religion/ethnicity, free text, JWT or serious-referral declarations.
- **ML-FR-02** FastAPI shall validate the request and return a finite score exposed in [0,100], raw output and versioned explanation evidence from the loaded package.
- **ML-FR-03** Deployment shall load the trusted compatible package after metadata, feature order, artifact size and SHA-256 checks, and pass startup inference before it is ready.
- **ML-FR-04** Java shall reject missing, incompatible or invalid response evidence and surface the failure to [underwriting](05-underwriting-workflow.md).

## Flow and contracts

- `POST /predict` takes `feature_schema_version` and nested `features`. Its 12 fields are `age`, `bmi`, `smoker`, `consumes_alcohol`, `medical_conditions`, `family_history`, `takes_medication`, `occupation_category`, `hazardous_activities`, `high_risk_travel`, `sum_assured` and `cover_to_income_ratio`. Java derives age on the submitted assessment date, high-precision BMI and (requested plus existing cover) ÷ annual income.
- Python validates age 18–65, BMI 12–60, sum assured ₹50,000–₹2,000,000 and ratio (0,20], plus strict Booleans and approved categories. Six condition flags and six family flags represent cardiovascular, respiratory, diabetes, cancer history, renal and other. Four numeric, five Boolean, twelve condition/family flags and one occupation column give **22 raw columns**. One-hot encoding the four occupations (office, light manual, heavy manual, hazardous) yields **25 encoded columns**.
- `200` returns `risk_score`, `raw_prediction`, model and schema versions, `explanation_method=PERTURBATION`, `key_factors` and nullable `base_value`/`other_factors_contribution` (both null for perturbation). The bounded score is the clipped raw prediction. Ranked signed changes compare the original prediction to a fixed reference replacement, with 1–5 unique factors. The changes describe model sensitivity and are neither additive nor causal attributions.
- `GET /health` indicates service liveness. `GET /ready` reports model readiness. Schema errors return `422`, unavailable/busy can return `503`, and internal prediction errors are sanitized. Java's defaults are a 2 s connect timeout and 5 s complete-response deadline, with a 16 KiB body limit and no automatic inference retry. Java validates version, score/evidence and permitted factors before passing the estimate to pricing. Historical Java SHAP compatibility does not enable SHAP in Python.

**Model evidence.** See the [frozen scorecard](../ml-service/README.md#model-evidence) for profile counts, model settings, teacher agreement and missed referrals. The [training workflow](../ml-service/training/train_model.py) adds noise to training labels only. Running it creates a separate teaching package.

## Acceptance and traceability

- Given a compatible package and valid features, when prediction is requested, then Python returns matching versions, bounded finite score and finite ranked factors.
- Given invalid features or incompatible metadata, when the request or model is validated, then inference does not proceed under that invalid contract.
- Given a malformed or timed-out response, when Java handles it, then [UW-FR-03](05-underwriting-workflow.md) governs PENDING.

[Wire contract](../ml-service/README.md), [model card](../ml-service/README.md#model-evidence), [feature mapper](../backend/src/main/java/com/insurance/onboarding/application/underwriting/MlRiskFeatureMapper.java), [Python schema](../ml-service/app/api/schemas.py), [inference](../ml-service/app/prediction/inference.py), [model loader](../ml-service/app/model_loading/model_loader.py), [API tests](../ml-service/tests/test_prediction_api.py), [package tests](../ml-service/tests/test_model_package.py), [Java adapter tests](../backend/src/test/java/com/insurance/onboarding/infrastructure/ml/MlAdapterContractTest.java).
