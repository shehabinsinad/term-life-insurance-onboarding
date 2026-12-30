from math import isclose

import numpy as np

from sklearn.pipeline import Pipeline

from app.prediction.explanation_groups import (
    LOGICAL_FEATURES,
    select_key_factors,
)

from app.prediction.explanation_reference import (
    PERTURBATION_REFERENCE,
)

from app.prediction.features import to_feature_frame

from app.api.schemas import (
    RiskFactor,
    RiskFeatures,
)


PREDICTION_MATCH_TOLERANCE = 1e-8


class ExplanationError(RuntimeError):
    """Raised when a valid explanation cannot be produced."""


def create_reference_replacements(
    features: RiskFeatures,
    reference: RiskFeatures,
) -> list[RiskFeatures]:
    """
    Creates one validated counterfactual per logical feature.

    Each counterfactual replaces exactly one logical feature
    with its fixed reference value.
    """

    original_values = features.model_dump()

    reference_values = reference.model_dump()

    expected_fields = set(LOGICAL_FEATURES)

    if (
        set(original_values) != expected_fields
        or set(reference_values) != expected_fields
    ):
        raise ValueError(
            "Perturbation feature contract mismatch."
        )

    replacements = []

    for feature_name in LOGICAL_FEATURES:

        modified = original_values.copy()

        modified[feature_name] = (
            reference_values[feature_name]
        )

        # Validate each generated profile instead of using
        # model_copy(update=...), which bypasses validation.
        replacements.append(
            RiskFeatures.model_validate(modified)
        )

    return replacements


class PerturbationExplainer:
    """
    Explains a prediction using one-feature replacements.

    Contributions are conditional prediction differences,
    not additive SHAP values.
    """

    def __init__(
        self,
        pipeline: Pipeline,
        reference: RiskFeatures = PERTURBATION_REFERENCE,
    ) -> None:

        self._pipeline = pipeline

        self._reference = reference

    def explain(
        self,
        features: RiskFeatures,
        raw_prediction: float,
    ) -> tuple[RiskFactor, ...]:

        if not np.isfinite(raw_prediction):
            raise ExplanationError(
                "Cannot explain a non-finite prediction."
            )

        replacements = create_reference_replacements(
            features,
            self._reference,
        )

        # First row verifies the original prediction.
        # Remaining rows correspond to LOGICAL_FEATURES.
        profiles = [
            features,
            *replacements,
        ]

        frame = to_feature_frame(profiles)

        predictions = np.asarray(
            self._pipeline.predict(frame),
            dtype=float,
        )

        expected_shape = (
            len(LOGICAL_FEATURES) + 1,
        )

        if predictions.shape != expected_shape:
            raise ExplanationError(
                "Unexpected perturbation prediction shape."
            )

        if not np.isfinite(predictions).all():
            raise ExplanationError(
                "Perturbation predictions must be finite."
            )

        original_prediction = float(
            predictions[0]
        )

        if not isclose(
            original_prediction,
            raw_prediction,
            rel_tol=0.0,
            abs_tol=PREDICTION_MATCH_TOLERANCE,
        ):
            raise ExplanationError(
                "Perturbation original prediction mismatch."
            )

        contributions = {}

        for name, replacement, prediction in zip(
            LOGICAL_FEATURES,
            replacements,
            predictions[1:],
            strict=True,
        ):

            # Identical feature values imply no change.
            # Avoid insignificant floating-point noise.
            if replacement == features:

                contribution = 0.0

            else:

                contribution = (
                    original_prediction
                    - float(prediction)
                )

            contributions[name] = contribution

        return select_key_factors(contributions)
