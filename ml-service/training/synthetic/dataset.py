from collections.abc import Sequence

import numpy as np
import pandas as pd

from app.prediction.features import (
    BINARY_FEATURES,
    FEATURE_COLUMNS,
    NUMERIC_FEATURES,
    TARGET_COLUMN,
    to_feature_frame,
)

from app.api.schemas import OccupationCategory

from training.synthetic.population_config import PopulationType

from training.synthetic.population_generator import (
    SyntheticApplicant,
)

from training.synthetic.teacher import teacher_score


METADATA_COLUMNS = (
    "sample_id",
    "population_source",
)


DATASET_COLUMNS = (
    METADATA_COLUMNS
    + FEATURE_COLUMNS
    + (TARGET_COLUMN,)
)


NUMERIC_LIMITS = {
    "age": (18, 65),
    "bmi": (12, 60),
    "sum_assured": (50_000, 2_000_000),
    "cover_to_income_ratio": (0, 20),
}


def build_dataset(
    applicants: Sequence[SyntheticApplicant],
    sample_prefix: str,
) -> pd.DataFrame:
    """
    Converts validated synthetic applicants into
    a labelled dataset with clean teacher targets.

    Supporting eligibility information is excluded.
    """

    if not applicants:
        raise ValueError(
            "Cannot build an empty dataset."
        )

    if not sample_prefix.strip():
        raise ValueError(
            "Sample prefix is required."
        )

    features = [
        applicant.features
        for applicant in applicants
    ]

    dataset = to_feature_frame(features)

    dataset.insert(
        0,
        "sample_id",
        [
            f"{sample_prefix}-{index:06d}"
            for index in range(1, len(applicants) + 1)
        ],
    )

    dataset.insert(
        1,
        "population_source",
        [
            applicant.population.value
            for applicant in applicants
        ],
    )

    dataset[TARGET_COLUMN] = [
        teacher_score(profile)
        for profile in features
    ]

    dataset = dataset.loc[
        :,
        list(DATASET_COLUMNS),
    ]

    validate_dataset(dataset)

    return dataset


def validate_dataset(
    dataset: pd.DataFrame,
) -> None:
    """
    Checks the structure, supported ranges and
    integrity of a prepared synthetic dataset.

    Raises ValueError when an invariant fails.
    """

    if dataset.empty:
        raise ValueError(
            "Dataset must not be empty."
        )

    if tuple(dataset.columns) != DATASET_COLUMNS:
        raise ValueError(
            "Unexpected dataset columns or column order."
        )

    if dataset.isna().any().any():
        raise ValueError(
            "Dataset contains missing values."
        )

    if dataset["sample_id"].duplicated().any():
        raise ValueError(
            "Dataset contains duplicate sample IDs."
        )

    if not dataset["sample_id"].map(
        lambda value: (
            isinstance(value, str)
            and bool(value.strip())
        )
    ).all():
        raise ValueError(
            "Dataset contains invalid sample IDs."
        )

    _validate_population_sources(dataset)

    _validate_numeric_features(dataset)

    _validate_binary_features(dataset)

    _validate_occupation_categories(dataset)

    _validate_target(dataset)


def _validate_population_sources(
    dataset: pd.DataFrame,
) -> None:

    supported_sources = {
        population.value
        for population in PopulationType
    }

    if not dataset["population_source"].isin(
        supported_sources
    ).all():

        raise ValueError(
            "Unsupported synthetic population source."
        )


def _validate_numeric_features(
    dataset: pd.DataFrame,
) -> None:

    for feature in NUMERIC_FEATURES:

        values = dataset[feature]

        if (
            not pd.api.types.is_numeric_dtype(values)
            or pd.api.types.is_bool_dtype(values)
        ):
            raise ValueError(
                f"{feature} must be numerical."
            )

        if not np.isfinite(
            values.to_numpy(dtype=float)
        ).all():

            raise ValueError(
                f"{feature} contains non-finite values."
            )

        minimum, maximum = NUMERIC_LIMITS[feature]

        if not values.between(
            minimum,
            maximum,
            inclusive="both",
        ).all():

            raise ValueError(
                f"{feature} is outside supported limits."
            )

    if not (
        dataset["cover_to_income_ratio"] > 0
    ).all():

        raise ValueError(
            "Coverage ratio must be positive."
        )

    ages = dataset["age"].to_numpy(dtype=float)

    if not np.equal(
        ages,
        np.floor(ages),
    ).all():

        raise ValueError(
            "Age must contain whole numbers."
        )


def _validate_binary_features(
    dataset: pd.DataFrame,
) -> None:

    for feature in BINARY_FEATURES:

        if not dataset[feature].isin(
            [0, 1]
        ).all():

            raise ValueError(
                f"{feature} must contain binary values."
            )


def _validate_occupation_categories(
    dataset: pd.DataFrame,
) -> None:

    supported_categories = {
        category.value
        for category in OccupationCategory
    }

    if not dataset["occupation_category"].isin(
        supported_categories
    ).all():

        raise ValueError(
            "Unsupported occupation category."
        )


def _validate_target(
    dataset: pd.DataFrame,
) -> None:

    target = dataset[TARGET_COLUMN]

    if (
        not pd.api.types.is_numeric_dtype(target)
        or pd.api.types.is_bool_dtype(target)
    ):
        raise ValueError(
            "Risk target must be numerical."
        )

    if not np.isfinite(
        target.to_numpy(dtype=float)
    ).all():

        raise ValueError(
            "Risk target contains non-finite values."
        )

    if not target.between(
        0,
        100,
        inclusive="both",
    ).all():

        raise ValueError(
            "Risk target must be between 0 and 100."
        )


def extract_features_and_target(
    dataset: pd.DataFrame,
) -> tuple[pd.DataFrame, pd.Series]:
    """
    Extracts model inputs through an explicit allowlist.

    Metadata and target columns cannot enter X.
    """

    validate_dataset(dataset)

    X = dataset.loc[
        :,
        list(FEATURE_COLUMNS),
    ].copy()

    y = dataset[TARGET_COLUMN].copy()

    return X, y