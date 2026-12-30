# Premium and offer

**ID** OFFER · **Status** Implemented · **Dependencies** [UW](05-underwriting-workflow.md), [ML](06-ml-risk-assessment.md), [POLICY](08-policy-issuance.md)

## Purpose, scope and actors

Java translates validated risk evidence into standard terms, conditional terms or referral. The owner reviews a stored offer. Rates are illustrative. Collection of premium installments and commercial rating are outside scope.

## Requirements and rules

- **OFFER-FR-01** Java shall classify the bounded ML score after rounding to an integer with HALF_UP, apply loading and exclusions, and produce an offer only for eligible outcomes.
- **OFFER-FR-02** Java shall calculate premiums and reconciled installments in INR and freeze the offer's pricing input, assessment-based entry age, amounts, schedule and exclusions.
- **OFFER-FR-03** An authorized owner shall see the persisted offer and permitted qualitative factors. Referral or pending shall provide no offer.

| Rounded score | Band | Loading/outcome |
| --- | --- | --- |
| 0–30 | LOW | 0%, conditional if exclusions apply |
| 31–40 | MEDIUM | 25%, conditional |
| 41–50 | MEDIUM | 50%, conditional |
| 51–60 | MEDIUM | 75%, conditional |
| 61–80 | HIGH | Referral |
| 81–100 | VERY_HIGH | Referral |

Hazardous activities and high-risk travel are the only automatic exclusions. Medical information drives risk or referral. Mandatory medical bypass occurs before this table. Offer decision is standard only if loading is zero and exclusions are empty.

| Factor | Rule |
| --- | --- |
| Base | Sum assured ÷ 1,000 × ₹1.50 |
| Age | 18–30 ×1.00, 31–40 ×1.20, 41–50 ×1.60, 51–65 ×2.40 |
| Term | 5–10 years ×0.90, 11–20 ×1.00, 21–30 ×1.15 |
| Smoker | ×1.50 if true, else ×1.00 |
| Loading | Raw annual = raw base × age × term × smoker × (1 + loading/100) |

Round raw base, standard and annual independently to two decimals HALF_UP. Loading amount = rounded annual − rounded standard. Annual, half-yearly, quarterly and monthly produce 1, 2, 4 or 12 installments. Regular = rounded annual ÷ count to two decimals HALF_UP. Final = rounded annual − regular × (count − 1).

## Flow, API, acceptance and traceability

Eligible completion writes the immutable offer snapshot with the assessment and history. The detail API exposes coverage term, entry age, sum assured, premium breakdown/schedule and exclusions. Offer response uses [POLICY](08-policy-issuance.md). Offers have no automatic expiry.

- Given ₹500,000 cover, a 30-year-old nonsmoker, 20 years, loading 0% and no exclusions, when priced monthly, then annual is ₹750 and each installment is ₹62.50.
- Given a rounded score of 61, when Java assesses it, then it refers and does not price an offer.
- Given an offer and a later read, when the owner requests details, then the original contractual amounts and exclusions are returned.

[Risk thresholds](../backend/src/main/java/com/insurance/onboarding/domain/underwriting/UnderwritingRiskRules.java), [pricing factors](../backend/src/main/java/com/insurance/onboarding/domain/pricing/TermLifePricingRules.java), [calculator](../backend/src/main/java/com/insurance/onboarding/domain/pricing/PremiumCalculator.java), [schedule](../backend/src/main/java/com/insurance/onboarding/domain/pricing/PaymentSchedule.java), [pricing tests](../backend/src/test/java/com/insurance/onboarding/domain/pricing/PremiumCalculationTest.java), [decision tests](../backend/src/test/java/com/insurance/onboarding/domain/underwriting/UnderwritingDecisionTest.java).
