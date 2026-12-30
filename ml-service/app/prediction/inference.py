import logging
from time import perf_counter

import numpy as np

from app.model_loading.model_loader import (
    LoadedModel,
    predict_raw,
)

from app.api.schemas import (
    ExplanationMethod,
    RiskFeatures,
    RiskPrediction,
)


logger = logging.getLogger(__name__)


class InferenceError(RuntimeError):
    """Raised when a valid inference response cannot be produced."""


class RiskInferenceService:
    """
    Coordinates prediction and explanation.

    Does not make underwriting decisions, calculate
    premiums or apply Java business rules.
    """

    def __init__(
        self,
        loaded_model: LoadedModel,
    ) -> None:

        self._model = loaded_model

    def predict(
        self,
        features: RiskFeatures,
    ) -> RiskPrediction:

        try:

            metadata = self._model.metadata
            logger.debug(
                "Preparing features for Random Forest inference: schema %s, %d raw and %d encoded columns.",
                metadata.feature_schema_version,
                len(metadata.feature_columns),
                len(metadata.encoded_feature_columns),
            )
            inference_started = perf_counter()
            raw_prediction = predict_raw(self._model.pipeline, features)
            logger.debug("Feature preparation and Random Forest inference took %.2f ms.",
                         (perf_counter() - inference_started) * 1000)

            risk_score = float(np.clip(raw_prediction, 0, 100))
            explanation_started = perf_counter()
            key_factors = self._model.explainer.explain(features, raw_prediction)
            logger.debug("Perturbation explanation took %.2f ms and returned %d factor(s).",
                         (perf_counter() - explanation_started) * 1000, len(key_factors))

            return RiskPrediction(
                risk_score=risk_score,

                raw_prediction=raw_prediction,

                model_version=(
                    self._model.metadata
                    .model_version
                ),

                feature_schema_version=(
                    self._model.metadata
                    .feature_schema_version
                ),

                explanation_method=ExplanationMethod.PERTURBATION,
                base_value=None,
                key_factors=key_factors,
                other_factors_contribution=None,
            )

        except MemoryError:

            raise

        except Exception as exc:

            raise InferenceError(
                "Unable to produce a valid inference response."
            ) from exc
