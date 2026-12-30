from typing import Annotated, Literal, Self

from pydantic import (
    BaseModel,
    ConfigDict,
    Field,
    TypeAdapter,
    field_validator,
    model_validator,
)

from app.prediction.features import (
    FEATURE_COLUMNS,
    FEATURE_SCHEMA_VERSION,
)

from app.prediction.preprocessing import ENCODED_FEATURE_COLUMNS

from app.prediction.explanation_reference import (
    PERTURBATION_REFERENCE,
    PERTURBATION_REFERENCE_VERSION,
)

from app.api.schemas import (
    ExplanationMethod,
    RiskFeatures,
)


PACKAGED_MODEL_FILENAME = "model.joblib"

MODEL_METADATA_FILENAME = "metadata.json"

SHA256_PATTERN = r"^[a-f0-9]{64}$"


class MetadataModel(BaseModel):

    model_config = ConfigDict(
        extra="forbid",
        frozen=True,
        allow_inf_nan=False,
        hide_input_in_errors=True,
    )


class ArtifactMetadata(MetadataModel):

    filename: Literal["model.joblib"]

    sha256: str = Field(
        pattern=SHA256_PATTERN
    )

    size_bytes: int = Field(
        gt=0,
        strict=True,
    )


class ModelEnvironment(MetadataModel):

    python: str = Field(min_length=1)

    scikit_learn: str = Field(min_length=1)

    numpy: str = Field(min_length=1)

    pandas: str = Field(min_length=1)

    joblib: str = Field(min_length=1)


class EstimatorMetadata(MetadataModel):

    family: Literal["RandomForestRegressor"]

    n_estimators: int = Field(
        gt=0,
        strict=True,
    )

    min_samples_leaf: int = Field(
        gt=0,
        strict=True,
    )

    max_features: float = Field(
        gt=0,
        le=1,
        strict=True,
    )

    random_state: int

    tree_nodes: int = Field(
        gt=0,
        strict=True,
    )

    weighting_strategy: Literal[
        "uniform",
        "moderate",
        "strong",
    ]


class ExplanationMetadata(MetadataModel):

    default_method: Literal[
        ExplanationMethod.PERTURBATION
    ]

    supported_methods: tuple[
        ExplanationMethod, ...
    ]

    perturbation_reference_version: str

    perturbation_reference: RiskFeatures

    maximum_key_factors: Literal[5]

    optional_shap_version: str = Field(
        min_length=1
    )

    @model_validator(mode="after")
    def validate_explanation_contract(self) -> Self:

        if self.supported_methods != (
            ExplanationMethod.PERTURBATION,
            ExplanationMethod.SHAP_TREE,
        ):
            raise ValueError(
                "Unsupported explanation strategy configuration."
            )

        if (
            self.perturbation_reference_version
            != PERTURBATION_REFERENCE_VERSION
        ):
            raise ValueError(
                "Perturbation reference version mismatch."
            )

        if (
            self.perturbation_reference
            != PERTURBATION_REFERENCE
        ):
            raise ValueError(
                "Perturbation reference values mismatch."
            )

        return self


class PopulationEvaluation(MetadataModel):

    samples: int = Field(gt=0)

    mae: float = Field(ge=0)

    rmse: float = Field(ge=0)

    r2: float = Field(le=1)

    risk_band_agreement: float = Field(
        ge=0,
        le=1,
    )

    decision_tier_agreement: float = Field(
        ge=0,
        le=1,
    )

    under_referral_rate: float = Field(
        ge=0,
        le=1,
    )

    false_referral_rate: float = Field(
        ge=0,
        le=1,
    )

    educational_targets_met: bool


class EvaluationMetadata(MetadataModel):

    evaluation_stage: Literal[
        "COMPREHENSIVE_EVALUATION_COMPLETE"
    ]

    test_mixture: PopulationEvaluation

    independent_stress: PopulationEvaluation

    monotonicity_pairs: int = Field(gt=0)

    material_violation_rate: float = Field(
        ge=0,
        le=1,
    )

    all_demonstration_checks_passed: Literal[True]

    all_educational_checks_passed: bool

    deployment_scope: Literal[
        "SYNTHETIC_EDUCATIONAL_PROTOTYPE"
    ]

    production_approved: Literal[False]


class ModelProvenance(MetadataModel):

    source_dataset_sha256: str = Field(
        pattern=SHA256_PATTERN
    )

    independent_stress_dataset_sha256: str = Field(
        pattern=SHA256_PATTERN
    )

    selection_report_sha256: str = Field(
        pattern=SHA256_PATTERN
    )

    holdout_report_sha256: str = Field(
        pattern=SHA256_PATTERN
    )

    sensitivity_report_sha256: str = Field(
        pattern=SHA256_PATTERN
    )

    explanation_benchmark_sha256: str = Field(
        pattern=SHA256_PATTERN
    )


class CompatibleModelMetadata(MetadataModel):
    model_version: str

    feature_schema_version: Literal["2.0"]

    teacher_version: str = Field(
        min_length=1
    )

    artifact: ArtifactMetadata

    environment: ModelEnvironment

    estimator: EstimatorMetadata

    feature_columns: tuple[str, ...]

    encoded_feature_columns: tuple[str, ...]

    @model_validator(mode="after")
    def validate_feature_contract(self) -> Self:

        if (
            self.feature_schema_version
            != FEATURE_SCHEMA_VERSION
        ):
            raise ValueError(
                "Model feature schema mismatch."
            )

        if self.feature_columns != FEATURE_COLUMNS:
            raise ValueError(
                "Raw feature column contract mismatch."
            )

        if (
            self.encoded_feature_columns
            != ENCODED_FEATURE_COLUMNS
        ):
            raise ValueError(
                "Encoded feature column contract mismatch."
            )

        return self

class ModelMetadata(CompatibleModelMetadata):
    """The frozen release metadata, including its historical evidence."""

    metadata_schema_version: Literal["1.0"]
    model_version: str = Field(pattern=r"^rf-v[1-9][0-9]*$")
    explanation: ExplanationMetadata
    evaluation: EvaluationMetadata
    provenance: ModelProvenance


class TeachingModelMetadata(CompatibleModelMetadata):
    """Integrity and compatibility metadata for a newly fitted teaching model."""

    metadata_schema_version: Literal["2.0"]
    model_version: Literal["rf-teaching-v1"]
    perturbation_reference_version: str

    @field_validator("perturbation_reference_version")
    @classmethod
    def validate_reference_version(cls, value: str) -> str:
        if value != PERTURBATION_REFERENCE_VERSION:
            raise ValueError("Perturbation reference version mismatch.")
        return value


PackageMetadata = Annotated[
    ModelMetadata | TeachingModelMetadata,
    Field(discriminator="metadata_schema_version"),
]
PACKAGE_METADATA = TypeAdapter(PackageMetadata)
