from app.api.schemas import (
    OccupationCategory,
    RiskFeatures,
)


PERTURBATION_REFERENCE_VERSION = "1.0"


PERTURBATION_REFERENCE = RiskFeatures(
    age=40,
    bmi=25.0,
    smoker=False,
    consumes_alcohol=False,
    medical_conditions=(),
    family_history=(),
    takes_medication=False,
    occupation_category=OccupationCategory.OFFICE,
    hazardous_activities=False,
    high_risk_travel=False,
    sum_assured=1_000_000.0,
    cover_to_income_ratio=8.0,
)