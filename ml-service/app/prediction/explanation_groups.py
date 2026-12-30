from collections.abc import Mapping

import numpy as np

from app.api.schemas import (
    ExplanationFeature,
    RiskFactor,
)


MAX_KEY_FACTORS = 5

LOGICAL_FEATURES = tuple(
    feature.value
    for feature in ExplanationFeature
)


def select_key_factors(
    contributions: Mapping[str, float],
    maximum: int = MAX_KEY_FACTORS,
) -> tuple[RiskFactor, ...]:

    if not 1 <= maximum <= MAX_KEY_FACTORS:
        raise ValueError(
            "Invalid maximum key-factor count."
        )

    if set(contributions) != set(
        LOGICAL_FEATURES
    ):
        raise ValueError(
            "Logical contribution mapping mismatch."
        )

    values = np.asarray(
        list(contributions.values()),
        dtype=float,
    )

    if not np.isfinite(values).all():
        raise ValueError(
            "Logical contributions must be finite."
        )

    # Absolute magnitude determines importance.
    # The original signed value is preserved.
    ranked = sorted(
        contributions.items(),

        key=lambda item: (
            -abs(item[1]),
            item[0],
        ),
    )

    return tuple(
        RiskFactor(feature=ExplanationFeature(name), contribution=float(contribution))
        for name, contribution in ranked[:maximum]
    )
