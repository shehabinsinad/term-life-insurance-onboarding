from sklearn.compose import ColumnTransformer
from sklearn.preprocessing import OneHotEncoder

from app.prediction.features import (
    BINARY_FEATURES,
    CATEGORICAL_FEATURES,
    NUMERIC_FEATURES,
)

from app.api.schemas import OccupationCategory


OCCUPATION_VALUES = tuple(
    category.value
    for category in OccupationCategory
)


ENCODED_FEATURE_COLUMNS = (
    NUMERIC_FEATURES
    + BINARY_FEATURES
    + tuple(
        f"occupation_category_{category}"
        for category in OCCUPATION_VALUES
    )
)


def create_preprocessor() -> ColumnTransformer:
    """
    Creates an unfitted preprocessing transformer.

    Numerical and binary inputs are preserved.
    Occupation categories are one-hot encoded
    using the explicit feature contract.
    """

    occupation_encoder = OneHotEncoder(
        categories=[list(OCCUPATION_VALUES)],
        handle_unknown="error",
        sparse_output=False,
        dtype=float,
    )

    return ColumnTransformer(
        transformers=[
            (
                "numeric",
                "passthrough",
                list(NUMERIC_FEATURES),
            ),
            (
                "binary",
                "passthrough",
                list(BINARY_FEATURES),
            ),
            (
                "occupation",
                occupation_encoder,
                list(CATEGORICAL_FEATURES),
            ),
        ],

        remainder="drop",

        verbose_feature_names_out=False,
    )