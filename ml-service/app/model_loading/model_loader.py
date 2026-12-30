import logging

from dataclasses import dataclass
from pathlib import Path
from typing import cast

import joblib
import numpy as np

from sklearn.compose import ColumnTransformer
from sklearn.ensemble import RandomForestRegressor
from sklearn.pipeline import Pipeline
from sklearn.utils.validation import check_is_fitted

from app.model_loading.artifact_integrity import (
    verify_artifact_integrity,
)

from app.config import RuntimeConfig

from app.prediction.features import (
    FEATURE_COLUMNS,
    to_feature_frame,
)

from app.model_loading.model_metadata import (
    MODEL_METADATA_FILENAME,
    PACKAGE_METADATA,
    PackageMetadata,
)

from app.prediction.perturbation_explainer import (
    PerturbationExplainer,
)

from app.prediction.preprocessing import (
    ENCODED_FEATURE_COLUMNS,
)

from app.model_loading.runtime_environment import verify_runtime_environment

from app.api.schemas import RiskFeatures


logger = logging.getLogger(__name__)


class ModelLoadingError(RuntimeError):
    """Raised when model initialization cannot complete."""


@dataclass(frozen=True)
class LoadedModel:
    """
    Runtime model resources initialized once per process.
    """

    metadata: PackageMetadata

    pipeline: Pipeline

    explainer: PerturbationExplainer


def load_model_metadata(
    package_directory: Path,
) -> PackageMetadata:

    metadata_path = (
        package_directory / MODEL_METADATA_FILENAME
    )

    if not metadata_path.is_file():

        raise ModelLoadingError(
            "Model metadata file is missing."
        )

    try:

        return PACKAGE_METADATA.validate_json(
            metadata_path.read_text(
                encoding="utf-8"
            )
        )

    except Exception as exc:

        raise ModelLoadingError(
            "Invalid model metadata."
        ) from exc


def verify_fitted_pipeline(
    pipeline: object,
    metadata: PackageMetadata,
) -> None:

    if not isinstance(pipeline, Pipeline):

        raise ModelLoadingError(
            "Model artifact is not a scikit-learn Pipeline."
        )

    if list(pipeline.named_steps) != [
        "preprocessor",
        "regressor",
    ]:

        raise ModelLoadingError(
            "Unexpected model pipeline structure."
        )

    preprocessor = pipeline.named_steps[
        "preprocessor"
    ]

    regressor = pipeline.named_steps[
        "regressor"
    ]

    if not isinstance(
        preprocessor,
        ColumnTransformer,
    ):

        raise ModelLoadingError(
            "Unexpected preprocessing component."
        )

    if not isinstance(
        regressor,
        RandomForestRegressor,
    ):

        raise ModelLoadingError(
            "Unexpected model estimator."
        )

    check_is_fitted(preprocessor)

    check_is_fitted(regressor)

    raw_names = tuple(
        pipeline.feature_names_in_
    )

    if raw_names != FEATURE_COLUMNS:

        raise ModelLoadingError(
            "Fitted pipeline input feature mismatch."
        )

    if raw_names != metadata.feature_columns:

        raise ModelLoadingError(
            "Pipeline and metadata feature mismatch."
        )

    encoded_names = tuple(
        preprocessor.get_feature_names_out()
    )

    if encoded_names != ENCODED_FEATURE_COLUMNS:

        raise ModelLoadingError(
            "Fitted encoded feature mismatch."
        )

    if encoded_names != metadata.encoded_feature_columns:

        raise ModelLoadingError(
            "Encoded metadata contract mismatch."
        )

    if regressor.n_features_in_ != len(
        ENCODED_FEATURE_COLUMNS
    ):

        raise ModelLoadingError(
            "Estimator input dimension mismatch."
        )

    estimator_metadata = metadata.estimator

    expected_parameters = {
        "n_estimators": (
            estimator_metadata.n_estimators
        ),

        "min_samples_leaf": (
            estimator_metadata.min_samples_leaf
        ),

        "max_features": (
            estimator_metadata.max_features
        ),

        "random_state": (
            estimator_metadata.random_state
        ),
    }

    actual_parameters = regressor.get_params()

    for name, expected in (
        expected_parameters.items()
    ):

        if actual_parameters[name] != expected:

            raise ModelLoadingError(
                f"Estimator parameter mismatch: {name}"
            )

    if len(regressor.estimators_) != (
        estimator_metadata.n_estimators
    ):

        raise ModelLoadingError(
            "Fitted estimator count mismatch."
        )

    actual_tree_nodes = sum(
        estimator.tree_.node_count

        for estimator in regressor.estimators_
    )

    if actual_tree_nodes != (
        estimator_metadata.tree_nodes
    ):

        raise ModelLoadingError(
            "Fitted tree-node count mismatch."
        )


def predict_raw(
    pipeline: Pipeline,
    features: RiskFeatures,
) -> float:

    frame = to_feature_frame(
        [features]
    )

    predictions = np.asarray(
        pipeline.predict(frame),
        dtype=float,
    )

    if predictions.shape != (1,):

        raise ModelLoadingError(
            "Unexpected model prediction shape."
        )

    raw_prediction = float(
        predictions[0]
    )

    if not np.isfinite(raw_prediction):

        raise ModelLoadingError(
            "Model prediction must be finite."
        )

    return raw_prediction


def load_model(
    config: RuntimeConfig,
) -> LoadedModel:

    logger.info(
        "Initializing packaged model."
    )

    try:

        metadata = load_model_metadata(
            config.model_package_dir
        )

        if metadata.model_version != (
            config.expected_model_version
        ):

            raise ModelLoadingError(
                "Unexpected packaged model version."
            )

        verify_runtime_environment(
            metadata.environment
        )

        artifact_path = (
            config.model_package_dir
            / metadata.artifact.filename
        )

        verify_artifact_integrity(
            artifact_path,

            metadata.artifact.sha256,

            metadata.artifact.size_bytes,
        )

        # SECURITY:
        # Only deserialize packages obtained from our
        # trusted packaging and distribution workflow.
        pipeline = joblib.load(
            artifact_path
        )

        verify_fitted_pipeline(
            pipeline,
            metadata,
        )

        pipeline = cast(
            Pipeline,
            pipeline,
        )

        loaded = LoadedModel(
            metadata=metadata,
            pipeline=pipeline,
            explainer=PerturbationExplainer(pipeline),
        )

    except ModelLoadingError:

        raise

    except Exception as exc:

        raise ModelLoadingError(
            "Unable to initialize packaged model."
        ) from exc

    logger.info("Packaged model loaded: version=%s", loaded.metadata.model_version)
    return loaded
