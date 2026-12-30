import numpy as np
import pandas as pd
import pytest

from app.prediction.features import FEATURE_COLUMNS, TARGET_COLUMN, to_feature_frame
from app.prediction.preprocessing import ENCODED_FEATURE_COLUMNS, create_preprocessor
from training.data_split import (
    create_stratification_labels,
    prepare_training_data,
    split_dataset,
)
from training.synthetic.dataset import build_dataset, extract_features_and_target
from training.synthetic.demo_profiles import healthy_profile, medium_risk_profile, very_high_risk_profile
from training.synthetic.population_generator import generate_mixture
from training.sample_weights import create_sample_weights
from training.synthetic.teacher import teacher_score
from training.train_model import verify_evaluation_isolation


def test_seeded_dataset():
    first = build_dataset(generate_mixture(total=200, seed=42), "MAIN")
    repeat = build_dataset(generate_mixture(total=200, seed=42), "MAIN")
    different = build_dataset(generate_mixture(total=200, seed=43), "MAIN")
    pd.testing.assert_frame_equal(first, repeat)
    assert not first.equals(different)
    assert first["sample_id"].is_unique
    assert first["cover_to_income_ratio"].between(0, 20, inclusive="right").all()


@pytest.mark.parametrize(("profile", "expected"), [
    (healthy_profile, 9.58),
    (medium_risk_profile, 46.43),
    (very_high_risk_profile, 92.62),
], ids=["healthy", "medium", "very-high"])
def test_reference_teacher_labels(profile, expected):
    assert round(teacher_score(profile()), 2) == expected


def test_teacher_increases_risk_for_smoking_and_caps_combined_risks():
    healthy = healthy_profile()
    assert teacher_score(healthy.model_copy(update={"smoker": True})) > teacher_score(healthy)
    high = very_high_risk_profile().model_copy(update={
        "age": 65,
        "bmi": 60.0,
        "hazardous_activities": True,
        "high_risk_travel": True,
        "cover_to_income_ratio": 20.0,
    })
    assert teacher_score(high) == 100.0


def test_exact_feature_encoding_excludes_labels_metadata_and_personal_fields():
    profiles = [healthy_profile(), medium_risk_profile(), very_high_risk_profile()]
    frame = to_feature_frame(profiles)
    assert tuple(frame.columns) == FEATURE_COLUMNS
    assert not {"name", "full_name", "gender", "email", "sample_id", "population_source", TARGET_COLUMN} & set(frame)
    assert frame["smoker"].tolist() == [0, 0, 1]
    assert frame["condition_diabetes"].tolist() == [0, 1, 1]

    encoder = create_preprocessor().set_output(transform="pandas")
    transformed = encoder.fit_transform(frame)
    assert tuple(transformed.columns) == ENCODED_FEATURE_COLUMNS
    assert transformed["occupation_category_OFFICE"].tolist() == [1, 0, 0]
    assert transformed["occupation_category_HEAVY_MANUAL"].tolist() == [0, 0, 1]


@pytest.fixture
def stratified_data(valid_risk_features):
    # Deliberately populate both sources in all four risk bands.
    rows = []
    row = to_feature_frame([valid_risk_features]).iloc[0].to_dict()
    for population in ("BASE_SYNTHETIC", "STRESS_SYNTHETIC"):
        for target in (20.0, 45.0, 70.0, 90.0):
            for _ in range(20):
                index = len(rows)
                rows.append({"sample_id": f"SYN-{index:03d}", "population_source": population,
                             **row, "sum_assured": 500_000 + index, TARGET_COLUMN: target})
    return pd.DataFrame(rows)


def test_split_is_disjoint_reproducible_and_stratified(stratified_data):
    split = split_dataset(stratified_data)
    repeat = split_dataset(stratified_data)
    partitions = (split.train, split.validation, split.test)
    assert tuple(map(len, partitions)) == (112, 24, 24)
    assert len(set().union(*(set(frame.sample_id) for frame in partitions))) == 160
    expected_strata = set(create_stratification_labels(stratified_data))
    for frame, expected in zip(partitions, (repeat.train, repeat.validation, repeat.test), strict=True):
        pd.testing.assert_frame_equal(frame, expected)
        assert set(create_stratification_labels(frame)) == expected_strata
    verify_evaluation_isolation(split.train, split.test)
    with pytest.raises(ValueError, match="overlap"):
        verify_evaluation_isolation(split.train, pd.concat([split.test, split.train.iloc[:1]]))
    with pytest.raises(ValueError, match="duplicates"):
        verify_evaluation_isolation(split.train, split.test.iloc[[0, 0]])


def test_noise_applies_only_to_fitting_labels_and_weights_use_clean_bands(stratified_data):
    split = split_dataset(stratified_data)
    clean = [frame.copy(deep=True) for frame in (split.train, split.validation, split.test)]
    features, noisy = prepare_training_data(split.train)
    _, repeated_noise = prepare_training_data(split.train)
    pd.testing.assert_series_equal(noisy, repeated_noise)
    assert tuple(features.columns) == FEATURE_COLUMNS
    assert noisy.between(0, 100).all()
    assert not np.array_equal(noisy, clean[0][TARGET_COLUMN])
    for after, before in zip((split.train, split.validation, split.test), clean, strict=True):
        pd.testing.assert_frame_equal(after, before)
        _, labels = extract_features_and_target(after)
        pd.testing.assert_series_equal(labels, before[TARGET_COLUMN])
    weights = create_sample_weights(pd.Series([30.49, 30.5, 60.49, 60.5, 80.49, 80.5]))
    assert weights.tolist() == [1, 1, 1, 3, 3, 5]
