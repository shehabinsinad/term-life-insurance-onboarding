from dataclasses import dataclass

import numpy as np
import pandas as pd

from sklearn.model_selection import train_test_split

from app.prediction.features import (
    FEATURE_COLUMNS,
    TARGET_COLUMN,
)

from training.synthetic.dataset import (
    extract_features_and_target,
    validate_dataset,
)

from training.score_policy import classify_risk


SPLIT_SEED = 42

NOISE_SEED = 43

TRAIN_FRACTION = 0.70
VALIDATION_FRACTION = 0.15
TEST_FRACTION = 0.15

LABEL_NOISE_STD = 1.5


@dataclass(frozen=True)
class DatasetSplits:

    train: pd.DataFrame

    validation: pd.DataFrame

    test: pd.DataFrame


def create_stratification_labels(
    dataset: pd.DataFrame,
) -> pd.Series:
    """
    Combines clean risk bands with synthetic
    population sources for stratified splitting.
    """

    risk_bands = dataset[TARGET_COLUMN].map(
        lambda score: classify_risk(score).value
    )

    return (
        dataset["population_source"]
        + ":"
        + risk_bands
    )


def split_dataset(
    dataset: pd.DataFrame,
    seed: int = SPLIT_SEED,
) -> DatasetSplits:

    validate_dataset(dataset)

    # The accepted dataset contains no duplicate
    # feature profiles. Reject future duplicates
    # rather than accidentally split them apart.
    if dataset.duplicated(
        subset=list(FEATURE_COLUMNS)
    ).any():

        raise ValueError(
            "Duplicate feature profiles detected. "
            "Grouped splitting is required."
        )

    strata = create_stratification_labels(
        dataset
    )

    # First split: 70% training, 30% temporary.
    train, temporary = train_test_split(
        dataset,
        test_size=(
            VALIDATION_FRACTION + TEST_FRACTION
        ),
        random_state=seed,
        stratify=strata,
        shuffle=True,
    )

    # Second split: divide the remaining 30%
    # equally into validation and test.
    validation, test = train_test_split(
        temporary,
        test_size=(
            TEST_FRACTION
            / (VALIDATION_FRACTION + TEST_FRACTION)
        ),
        random_state=seed,
        stratify=create_stratification_labels(
            temporary
        ),
        shuffle=True,
    )

    splits = DatasetSplits(
        train=train.reset_index(drop=True),
        validation=validation.reset_index(drop=True),
        test=test.reset_index(drop=True),
    )

    validate_splits(
        dataset,
        splits,
    )

    return splits


def validate_splits(
    original: pd.DataFrame,
    splits: DatasetSplits,
) -> None:
    """Verifies partition completeness and isolation."""

    for partition in (
        splits.train,
        splits.validation,
        splits.test,
    ):

        validate_dataset(partition)

        if set(
            create_stratification_labels(partition)
        ) != set(
            create_stratification_labels(original)
        ):
            raise ValueError(
                "A dataset partition is missing "
                "a required stratification group."
            )

    train_ids = set(
        splits.train["sample_id"]
    )

    validation_ids = set(
        splits.validation["sample_id"]
    )

    test_ids = set(
        splits.test["sample_id"]
    )

    if not train_ids.isdisjoint(validation_ids):
        raise ValueError(
            "Training and validation overlap."
        )

    if not train_ids.isdisjoint(test_ids):
        raise ValueError(
            "Training and test overlap."
        )

    if not validation_ids.isdisjoint(test_ids):
        raise ValueError(
            "Validation and test overlap."
        )

    all_ids = (
        train_ids
        | validation_ids
        | test_ids
    )

    if all_ids != set(original["sample_id"]):
        raise ValueError(
            "Dataset split lost or added observations."
        )

    combined = pd.concat(
        [
            splits.train,
            splits.validation,
            splits.test,
        ],
        ignore_index=True,
    )

    if combined.duplicated(
        subset=list(FEATURE_COLUMNS)
    ).any():

        raise ValueError(
            "Duplicate feature profiles detected "
            "across dataset partitions."
        )

    # Confirm that partitioning preserved the
    # actual feature values and clean labels.
    pd.testing.assert_frame_equal(
        original.sort_values("sample_id")
        .reset_index(drop=True),

        combined.sort_values("sample_id")
        .reset_index(drop=True),
    )


def add_training_label_noise(
    clean_target: pd.Series,
    seed: int = NOISE_SEED,
    standard_deviation: float = LABEL_NOISE_STD,
) -> pd.Series:
    """
    Creates a noisy training target without
    modifying the original clean labels.
    """

    if clean_target.empty:
        raise ValueError(
            "Training target must not be empty."
        )

    if (
        not np.isfinite(standard_deviation)
        or standard_deviation < 0
    ):

        raise ValueError(
            "Noise standard deviation must be "
            "finite and nonnegative."
        )

    values = clean_target.to_numpy(
        dtype=float,
        copy=True,
    )

    if not np.isfinite(values).all():
        raise ValueError(
            "Training targets must be finite."
        )

    if ((values < 0) | (values > 100)).any():
        raise ValueError(
            "Clean training targets are out of range."
        )

    rng = np.random.default_rng(seed)

    noise = rng.normal(
        loc=0.0,
        scale=standard_deviation,
        size=len(values),
    )

    noisy_values = np.clip(
        values + noise,
        0.0,
        100.0,
    )

    return pd.Series(
        noisy_values,
        index=clean_target.index,
        name="noisy_risk_score",
    )


def prepare_training_data(
    training_dataset: pd.DataFrame,
) -> tuple[pd.DataFrame, pd.Series]:

    X_train, clean_target = (
        extract_features_and_target(
            training_dataset
        )
    )

    y_train = add_training_label_noise(
        clean_target
    )

    return X_train, y_train