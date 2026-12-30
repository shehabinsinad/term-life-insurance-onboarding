import numpy as np

from sklearn.metrics import (
    mean_absolute_error,
    mean_squared_error,
    r2_score,
)

from training.score_policy import (
    DecisionTier,
    RiskBand,
    classify_decision_tier,
    classify_risk,
)


EDUCATIONAL_TARGETS = {
    "mae_maximum": 2.5,
    "r2_minimum": 0.95,
    "risk_band_agreement_minimum": 0.90,
    "decision_tier_agreement_minimum": 0.85,
    "under_referral_rate_maximum": 0.10,
}


def validate_score_array(
    values,
    name: str,
) -> np.ndarray:

    array = np.asarray(
        values,
        dtype=float,
    )

    if array.ndim != 1 or array.size == 0:
        raise ValueError(
            f"{name} must be a nonempty "
            "one-dimensional array."
        )

    if not np.isfinite(array).all():
        raise ValueError(
            f"{name} contains non-finite values."
        )

    return array


def clip_predictions(
    predictions,
) -> np.ndarray:

    values = validate_score_array(
        predictions,
        "Predictions",
    )

    return np.clip(
        values,
        0.0,
        100.0,
    )


def safe_rate(
    numerator: int,
    denominator: int,
) -> float | None:

    if denominator == 0:
        return None

    return numerator / denominator


def evaluate_predictions(
    actual_scores,
    raw_predictions,
) -> dict:
    """
    Evaluates continuous regression predictions
    and their downstream score-based decisions.

    Decision comparisons use the clipped score
    and Java-compatible HALF_UP normalization.
    """

    actual = validate_score_array(
        actual_scores,
        "Actual scores",
    )

    raw = validate_score_array(
        raw_predictions,
        "Raw predictions",
    )

    if len(actual) != len(raw):
        raise ValueError(
            "Actual and predicted counts differ."
        )

    if ((actual < 0) | (actual > 100)).any():
        raise ValueError(
            "Actual scores must be between 0 and 100."
        )

    predicted = clip_predictions(raw)

    actual_bands = np.array(
        [
            classify_risk(score).value
            for score in actual
        ]
    )

    predicted_bands = np.array(
        [
            classify_risk(score).value
            for score in predicted
        ]
    )

    actual_tiers = np.array(
        [
            classify_decision_tier(score).value
            for score in actual
        ]
    )

    predicted_tiers = np.array(
        [
            classify_decision_tier(score).value
            for score in predicted
        ]
    )

    actual_referral = (
        actual_tiers
        == DecisionTier.REFERRAL.value
    )

    predicted_referral = (
        predicted_tiers
        == DecisionTier.REFERRAL.value
    )

    under_referral_count = int(
        np.count_nonzero(
            actual_referral
            & ~predicted_referral
        )
    )

    false_referral_count = int(
        np.count_nonzero(
            ~actual_referral
            & predicted_referral
        )
    )

    actual_referral_count = int(
        np.count_nonzero(actual_referral)
    )

    actual_non_referral_count = int(
        np.count_nonzero(~actual_referral)
    )

    per_band = {}

    for band in RiskBand:

        mask = actual_bands == band.value

        count = int(np.count_nonzero(mask))

        per_band[band.value] = {
            "count": count,

            "mae": (
                float(
                    mean_absolute_error(
                        actual[mask],
                        predicted[mask],
                    )
                )
                if count
                else None
            ),

            "agreement": (
                float(
                    np.mean(
                        actual_bands[mask]
                        == predicted_bands[mask]
                    )
                )
                if count
                else None
            ),
        }

    # R² is not meaningful for a constant target
    # or fewer than two observations.
    r2_available = (
        len(actual) >= 2
        and np.ptp(actual) > 0
    )

    return {
        "samples": int(len(actual)),

        "mae": float(
            mean_absolute_error(
                actual,
                predicted,
            )
        ),

        "rmse": float(
            np.sqrt(
                mean_squared_error(
                    actual,
                    predicted,
                )
            )
        ),

        "r2": (
            float(
                r2_score(
                    actual,
                    predicted,
                )
            )
            if r2_available
            else None
        ),

        "raw_mae": float(
            mean_absolute_error(
                actual,
                raw,
            )
        ),

        "raw_rmse": float(
            np.sqrt(
                mean_squared_error(
                    actual,
                    raw,
                )
            )
        ),

        "clipped_prediction_count": int(
            np.count_nonzero(
                (raw < 0) | (raw > 100)
            )
        ),

        "risk_band_agreement": float(
            np.mean(
                actual_bands == predicted_bands
            )
        ),

        "decision_tier_agreement": float(
            np.mean(
                actual_tiers == predicted_tiers
            )
        ),

        "actual_referral_count": (
            actual_referral_count
        ),

        "actual_non_referral_count": (
            actual_non_referral_count
        ),

        "under_referral_count": (
            under_referral_count
        ),

        "under_referral_rate": safe_rate(
            under_referral_count,
            actual_referral_count,
        ),

        "false_referral_count": (
            false_referral_count
        ),

        "false_referral_rate": safe_rate(
            false_referral_count,
            actual_non_referral_count,
        ),

        "per_band": per_band,
    }


def assess_educational_targets(
    metrics: dict,
) -> dict:

    requirements = {
        "mae": (
            metrics["mae"],
            EDUCATIONAL_TARGETS["mae_maximum"],
            "maximum",
        ),

        "r2": (
            metrics["r2"],
            EDUCATIONAL_TARGETS["r2_minimum"],
            "minimum",
        ),

        "risk_band_agreement": (
            metrics["risk_band_agreement"],
            EDUCATIONAL_TARGETS[
                "risk_band_agreement_minimum"
            ],
            "minimum",
        ),

        "decision_tier_agreement": (
            metrics["decision_tier_agreement"],
            EDUCATIONAL_TARGETS[
                "decision_tier_agreement_minimum"
            ],
            "minimum",
        ),

        "under_referral_rate": (
            metrics["under_referral_rate"],
            EDUCATIONAL_TARGETS[
                "under_referral_rate_maximum"
            ],
            "maximum",
        ),
    }

    results = {}

    for name, (actual, target, direction) in (
        requirements.items()
    ):

        if actual is None:

            passed = False

        elif direction == "minimum":

            passed = actual >= target

        else:

            passed = actual <= target

        results[name] = {
            "actual": actual,
            "target": target,
            "direction": direction,
            "passed": bool(passed),
        }

    return {
        "all_passed": all(
            result["passed"]
            for result in results.values()
        ),

        "checks": results,
    }