from math import fsum

from app.api.schemas import (
    MedicalConditionCategory,
    OccupationCategory,
    RiskFeatures,
)


TEACHER_VERSION = "1.0"

BASE_SCORE = 8.0

MIN_SCORE = 0.0
MAX_SCORE = 100.0


MEDICAL_WEIGHTS = {
    MedicalConditionCategory.CARDIOVASCULAR: 14.0,
    MedicalConditionCategory.RESPIRATORY: 9.0,
    MedicalConditionCategory.DIABETES: 12.0,
    MedicalConditionCategory.CANCER_HISTORY: 10.0,
    MedicalConditionCategory.RENAL: 14.0,
    MedicalConditionCategory.OTHER: 5.0,
}


OCCUPATION_WEIGHTS = {
    OccupationCategory.OFFICE: 0.0,
    OccupationCategory.LIGHT_MANUAL: 2.0,
    OccupationCategory.HEAVY_MANUAL: 5.0,
    OccupationCategory.HAZARDOUS: 10.0,
}


def age_points(age: int) -> float:
    """Bounded nonlinear age contribution."""

    return 14.0 * ((age - 18) / 47) ** 1.6


def bmi_points(bmi: float) -> float:
    """Piecewise U-shaped synthetic BMI contribution."""

    if bmi < 18.5:
        return min(
            6.0,
            0.8 * (18.5 - bmi),
        )

    if bmi <= 25:
        return 0.0

    if bmi <= 30:
        return 0.6 * (bmi - 25)

    if bmi <= 40:
        return 3.0 + (bmi - 30)

    return min(
        18.0,
        13.0 + 0.5 * (bmi - 40),
    )


def smoking_points(
    age: int,
    smoker: bool,
) -> float:

    if not smoker:
        return 0.0

    age_interaction = min(
        7.0,
        0.2 * max(0, age - 30),
    )

    return 12.0 + age_interaction


def medical_condition_points(
    conditions: tuple[MedicalConditionCategory, ...],
) -> float:
    """
    Largest condition receives its full weight.
    Remaining conditions receive partial weights.
    """

    if not conditions:
        return 0.0

    weights = sorted(
        (
            MEDICAL_WEIGHTS[condition]
            for condition in conditions
        ),
        reverse=True,
    )

    total = weights[0] + 0.6 * fsum(weights[1:])

    return min(32.0, total)


def medical_interaction_points(
    features: RiskFeatures,
) -> float:

    conditions = set(features.medical_conditions)

    points = 0.0

    if (
        MedicalConditionCategory.CARDIOVASCULAR
        in conditions
        and features.age >= 50
    ):
        points += 4.0

    if (
        MedicalConditionCategory.DIABETES
        in conditions
        and features.bmi >= 30
    ):
        points += 4.0

    if (
        MedicalConditionCategory.RESPIRATORY
        in conditions
        and features.smoker
    ):
        points += 4.0

    return points


def medication_points(
    takes_medication: bool,
    has_conditions: bool,
) -> float:

    if not takes_medication:
        return 0.0

    return 1.0 if has_conditions else 2.0


def family_history_points(
    categories: tuple[MedicalConditionCategory, ...],
) -> float:

    points = fsum(
        1.0
        if category == MedicalConditionCategory.OTHER
        else 3.0
        for category in categories
    )

    return min(6.0, points)


def coverage_ratio_points(
    ratio: float,
) -> float:

    return min(
        6.0,
        6.0 * max(0.0, ratio - 8.0) / 12.0,
    )


def sum_assured_points(
    sum_assured: float,
) -> float:

    return min(
        4.0,
        4.0 * max(
            0.0,
            sum_assured - 1_000_000,
        ) / 1_000_000,
    )


def teacher_score_breakdown(
    features: RiskFeatures,
) -> dict[str, float]:
    """
    Returns the individual components of the
    synthetic teacher function.

    These are predefined scoring components,
    not trained-model SHAP values.
    """

    return {
        "baseline": BASE_SCORE,

        "age": age_points(features.age),

        "bmi": bmi_points(features.bmi),

        "smoker": smoking_points(
            features.age,
            features.smoker,
        ),

        "consumes_alcohol": (
            3.0 if features.consumes_alcohol else 0.0
        ),

        "medical_conditions": (
            medical_condition_points(
                features.medical_conditions
            )
        ),

        "medical_interactions": (
            medical_interaction_points(features)
        ),

        "takes_medication": medication_points(
            features.takes_medication,
            bool(features.medical_conditions),
        ),

        "family_history": family_history_points(
            features.family_history
        ),

        "occupation_category": OCCUPATION_WEIGHTS[
            features.occupation_category
        ],

        "hazardous_activities": (
            4.0 if features.hazardous_activities else 0.0
        ),

        "high_risk_travel": (
            3.0 if features.high_risk_travel else 0.0
        ),

        "cover_to_income_ratio": coverage_ratio_points(
            features.cover_to_income_ratio
        ),

        "sum_assured": sum_assured_points(
            features.sum_assured
        ),
    }


def teacher_score(
    features: RiskFeatures,
) -> float:
    """
    Produces a deterministic, continuous synthetic
    target score between zero and one hundred.

    The supplied profile must already represent
    an eligible, non-mandatory-referral applicant.
    """

    breakdown = teacher_score_breakdown(features)

    raw_score = fsum(breakdown.values())

    return min(
        MAX_SCORE,
        max(MIN_SCORE, raw_score),
    )