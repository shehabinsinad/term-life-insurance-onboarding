import numpy as np
import pandas as pd

from training.score_policy import (
    RiskBand,
    classify_risk,
)


STRONG_WEIGHTS = {
    RiskBand.LOW: 1.0,
    RiskBand.MEDIUM: 1.0,
    RiskBand.HIGH: 3.0,
    RiskBand.VERY_HIGH: 5.0,
}


def create_sample_weights(
    clean_target: pd.Series,
) -> pd.Series:
    """
    Calculates training weights from clean
    synthetic teacher scores.

    The original target is not modified.
    """

    if clean_target.empty:
        raise ValueError(
            "Training target must not be empty."
        )

    values = clean_target.to_numpy(
        dtype=float,
        copy=True,
    )

    if not np.isfinite(values).all():
        raise ValueError(
            "Training scores must be finite."
        )

    if ((values < 0) | (values > 100)).any():
        raise ValueError(
            "Training scores must be between 0 and 100."
        )

    weights = [
        STRONG_WEIGHTS[classify_risk(score)]
        for score in values
    ]

    return pd.Series(
        weights,
        index=clean_target.index,
        dtype=float,
        name="sample_weight",
    )
