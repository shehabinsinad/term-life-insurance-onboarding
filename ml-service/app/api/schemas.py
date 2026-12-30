from enum import Enum
from math import isclose
from typing import Annotated, Literal

from pydantic import (
    BaseModel,
    ConfigDict,
    Field,
    StrictBool,
    StrictInt,
    field_validator,
    model_validator,
)


FEATURE_SCHEMA_VERSION = "2.0"


class OccupationCategory(str, Enum):
    OFFICE = "OFFICE"
    LIGHT_MANUAL = "LIGHT_MANUAL"
    HEAVY_MANUAL = "HEAVY_MANUAL"
    HAZARDOUS = "HAZARDOUS"


class MedicalConditionCategory(str, Enum):
    CARDIOVASCULAR = "CARDIOVASCULAR"
    RESPIRATORY = "RESPIRATORY"
    DIABETES = "DIABETES"
    CANCER_HISTORY = "CANCER_HISTORY"
    RENAL = "RENAL"
    OTHER = "OTHER"


class ExplanationFeature(str, Enum):
    AGE = "age"
    BMI = "bmi"
    SMOKER = "smoker"
    CONSUMES_ALCOHOL = "consumes_alcohol"
    MEDICAL_CONDITIONS = "medical_conditions"
    FAMILY_HISTORY = "family_history"
    TAKES_MEDICATION = "takes_medication"
    OCCUPATION_CATEGORY = "occupation_category"
    HAZARDOUS_ACTIVITIES = "hazardous_activities"
    HIGH_RISK_TRAVEL = "high_risk_travel"
    SUM_ASSURED = "sum_assured"
    COVER_TO_INCOME_RATIO = "cover_to_income_ratio"


class ExplanationMethod(str, Enum):
    SHAP_TREE = "SHAP_TREE"
    PERTURBATION = "PERTURBATION"


class RiskFeatures(BaseModel):
    """
    Approved inputs for the Synthetic Underwriting
    Risk Index model.

    Java owns business eligibility validation and
    mandatory medical referral decisions.
    """

    model_config = ConfigDict(
        extra="forbid",
        allow_inf_nan=False,
        frozen=True,
        hide_input_in_errors=True,
    )

    age: Annotated[
        StrictInt,
        Field(ge=18, le=65),
    ]

    bmi: Annotated[
        float,
        Field(strict=True, ge=12, le=60),
    ]

    smoker: StrictBool

    consumes_alcohol: StrictBool

    medical_conditions: tuple[
        MedicalConditionCategory, ...
    ]

    family_history: tuple[
        MedicalConditionCategory, ...
    ]

    takes_medication: StrictBool

    occupation_category: OccupationCategory

    hazardous_activities: StrictBool

    high_risk_travel: StrictBool

    sum_assured: Annotated[
        float,
        Field(strict=True, ge=50_000, le=2_000_000),
    ]

    cover_to_income_ratio: Annotated[
        float,
        Field(strict=True, gt=0, le=20),
    ]

    @field_validator(
        "medical_conditions",
        "family_history",
    )
    @classmethod
    def validate_categories(
        cls,
        categories: tuple[MedicalConditionCategory, ...],
    ) -> tuple[MedicalConditionCategory, ...]:

        if len(categories) != len(set(categories)):
            raise ValueError(
                "Medical categories must not contain duplicates."
            )

        return tuple(
            sorted(
                categories,
                key=lambda category: category.value,
            )
        )


class RiskRequest(BaseModel):
    """
    Versioned inference request.

    Contract metadata is deliberately separated
    from predictive model features.
    """

    model_config = ConfigDict(
        extra="forbid",
        frozen=True,
        hide_input_in_errors=True,
    )

    feature_schema_version: Literal["2.0"]

    features: RiskFeatures


class RiskFactor(BaseModel):
    """
    Signed contribution to an individual prediction.

    Its interpretation depends on the explanation
    method used.
    """

    model_config = ConfigDict(
        extra="forbid",
        allow_inf_nan=False,
        frozen=True,
        hide_input_in_errors=True,
    )

    feature: ExplanationFeature

    contribution: Annotated[
        float,
        Field(strict=True),
    ]


class RiskPrediction(BaseModel):
    """
    Versioned prediction evidence returned to Java.

    Insurance decisions and premium calculations
    are intentionally excluded.
    """

    model_config = ConfigDict(
        extra="forbid",
        allow_inf_nan=False,
        frozen=True,
        hide_input_in_errors=True,
    )

    risk_score: Annotated[
        float,
        Field(strict=True, ge=0, le=100),
    ]

    raw_prediction: Annotated[
        float,
        Field(strict=True),
    ]

    model_version: Annotated[
        str,
        Field(min_length=1, max_length=100),
    ]

    feature_schema_version: Literal["2.0"]

    explanation_method: Literal[ExplanationMethod.PERTURBATION]

    base_value: Annotated[
        float,
        Field(strict=True),
    ] | None

    key_factors: Annotated[
        tuple[RiskFactor, ...],
        Field(min_length=1, max_length=5),
    ]

    other_factors_contribution: Annotated[
        float,
        Field(strict=True),
    ] | None

    @field_validator("model_version")
    @classmethod
    def validate_model_version(
        cls,
        value: str,
    ) -> str:

        normalized = value.strip()

        if not normalized:
            raise ValueError(
                "Model version is required."
            )

        return normalized

    @field_validator("key_factors")
    @classmethod
    def validate_unique_factors(
        cls,
        factors: tuple[RiskFactor, ...],
    ) -> tuple[RiskFactor, ...]:

        names = [
            factor.feature
            for factor in factors
        ]

        if len(names) != len(set(names)):
            raise ValueError(
                "Prediction factors must be unique."
            )

        return factors

    @model_validator(mode="after")
    def validate_prediction_evidence(
        self,
    ) -> "RiskPrediction":

        expected_score = min(
            100.0,
            max(0.0, self.raw_prediction),
        )

        if not isclose(
            self.risk_score,
            expected_score,
            rel_tol=0.0,
            abs_tol=1e-9,
        ):
            raise ValueError(
                "Risk score must match the clipped raw prediction."
            )

        if (
            self.base_value is not None
            or self.other_factors_contribution is not None
        ):
            raise ValueError(
                "Perturbation explanations require null base and remaining contribution."
            )
        return self
