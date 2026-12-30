from typing import Literal

from pydantic import BaseModel, ConfigDict

from app.api.schemas import ExplanationMethod


class ApiResponseModel(BaseModel):

    model_config = ConfigDict(
        extra="forbid",
        frozen=True,
    )


class HealthResponse(ApiResponseModel):

    status: Literal["UP"]

    service: Literal[
        "term-life-underwriting-ml"
    ]


class ReadinessResponse(ApiResponseModel):

    status: Literal["READY"]

    model_version: str

    feature_schema_version: str

    configured_explanation_method: Literal[ExplanationMethod.PERTURBATION]

    deployment_scope: Literal[
        "SYNTHETIC_EDUCATIONAL_PROTOTYPE"
    ]

    production_approved: Literal[False]


class ErrorResponse(ApiResponseModel):

    code: str

    message: str