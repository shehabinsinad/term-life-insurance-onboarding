from collections.abc import Iterable

import pandas as pd

from app.api.schemas import (
    FEATURE_SCHEMA_VERSION,
    MedicalConditionCategory,
    RiskFeatures,
)


NUMERIC_FEATURES = (
    "age",
    "bmi",
    "sum_assured",
    "cover_to_income_ratio",
)


BOOLEAN_FEATURES = (
    "smoker",
    "consumes_alcohol",
    "takes_medication",
    "hazardous_activities",
    "high_risk_travel",
)


CONDITION_FEATURES = tuple(
    f"condition_{category.value.lower()}"
    for category in MedicalConditionCategory
)


FAMILY_HISTORY_FEATURES = tuple(
    f"family_{category.value.lower()}"
    for category in MedicalConditionCategory
)


BINARY_FEATURES = (
    BOOLEAN_FEATURES
    + CONDITION_FEATURES
    + FAMILY_HISTORY_FEATURES
)


CATEGORICAL_FEATURES = (
    "occupation_category",
)


FEATURE_COLUMNS = (
    NUMERIC_FEATURES
    + BINARY_FEATURES
    + CATEGORICAL_FEATURES
)


TARGET_COLUMN = "risk_score"


def to_feature_row(
    features: RiskFeatures,
) -> dict[str, int | float | str]:
    """
    Converts one validated risk profile into
    the shared tabular model representation.

    No eligibility decisions or derived-value
    calculations are performed here.
    """

    medical_conditions = set(
        features.medical_conditions
    )

    family_history = set(
        features.family_history
    )

    row: dict[str, int | float | str] = {
        "age": features.age,
        "bmi": features.bmi,
        "sum_assured": features.sum_assured,
        "cover_to_income_ratio": (
            features.cover_to_income_ratio
        ),
        "smoker": int(features.smoker),
        "consumes_alcohol": int(
            features.consumes_alcohol
        ),
        "takes_medication": int(
            features.takes_medication
        ),
        "hazardous_activities": int(
            features.hazardous_activities
        ),
        "high_risk_travel": int(
            features.high_risk_travel
        ),
        "occupation_category": (
            features.occupation_category.value
        ),
    }

    for category in MedicalConditionCategory:

        suffix = category.value.lower()

        row[f"condition_{suffix}"] = int(
            category in medical_conditions
        )

        row[f"family_{suffix}"] = int(
            category in family_history
        )

    return {
        column: row[column]
        for column in FEATURE_COLUMNS
    }


def to_feature_frame(
    profiles: Iterable[RiskFeatures],
) -> pd.DataFrame:
    """
    Creates a deterministic feature frame for
    offline training and online inference.
    """

    rows = [
        to_feature_row(profile)
        for profile in profiles
    ]

    if not rows:
        raise ValueError(
            "At least one risk profile is required."
        )

    return pd.DataFrame(
        rows,
        columns=list(FEATURE_COLUMNS),
    )