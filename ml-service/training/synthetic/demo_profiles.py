from app.api.schemas import RiskFeatures


def healthy_profile() -> RiskFeatures:

    return RiskFeatures(
        age=30,
        bmi=22.5,
        smoker=False,
        consumes_alcohol=False,
        medical_conditions=(),
        family_history=(),
        takes_medication=False,
        occupation_category="OFFICE",
        hazardous_activities=False,
        high_risk_travel=False,
        sum_assured=500_000,
        cover_to_income_ratio=500_000 / 600_000,
    )


def medium_risk_profile() -> RiskFeatures:

    return RiskFeatures(
        age=44,
        bmi=31.0,
        smoker=False,
        consumes_alcohol=True,
        medical_conditions=(
            "DIABETES",
        ),
        family_history=(
            "DIABETES",
        ),
        takes_medication=True,
        occupation_category="LIGHT_MANUAL",
        hazardous_activities=True,
        high_risk_travel=False,
        sum_assured=1_000_000,
        cover_to_income_ratio=2.0,
    )


def very_high_risk_profile() -> RiskFeatures:

    return RiskFeatures(
        age=58,
        bmi=38.0,
        smoker=True,
        consumes_alcohol=True,
        medical_conditions=(
            "CARDIOVASCULAR",
            "DIABETES",
        ),
        family_history=(
            "CARDIOVASCULAR",
        ),
        takes_medication=True,
        occupation_category="HEAVY_MANUAL",
        hazardous_activities=False,
        high_risk_travel=False,
        sum_assured=1_500_000,
        cover_to_income_ratio=12.0,
    )


def demonstration_profiles() -> dict[str, RiskFeatures]:

    return {
        "healthy": healthy_profile(),
        "medium_risk": medium_risk_profile(),
        "very_high_risk": very_high_risk_profile(),
    }