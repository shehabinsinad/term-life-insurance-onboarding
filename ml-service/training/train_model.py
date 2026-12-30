
"""Fit one Random Forest on the selected synthetic training population."""

import argparse
from hashlib import sha256
from io import StringIO
import json
from pathlib import Path
from time import perf_counter

import joblib
import pandas as pd
from sklearn.pipeline import Pipeline

from app.model_loading.artifact_integrity import calculate_file_sha256
from app.config import DEFAULT_MODEL_PACKAGE_DIR, PROJECT_ROOT, RuntimeConfig
from app.prediction.explanation_reference import PERTURBATION_REFERENCE_VERSION
from app.prediction.features import FEATURE_COLUMNS, FEATURE_SCHEMA_VERSION, TARGET_COLUMN
from app.model_loading.model_metadata import (
    MODEL_METADATA_FILENAME,
    PACKAGED_MODEL_FILENAME,
    TeachingModelMetadata,
)
from app.prediction.preprocessing import ENCODED_FEATURE_COLUMNS
from app.runtime import initialize_runtime
from app.model_loading.runtime_environment import current_model_environment
from training.data_split import LABEL_NOISE_STD, NOISE_SEED, SPLIT_SEED, prepare_training_data, split_dataset
from training.synthetic.dataset import build_dataset, extract_features_and_target
from training.model_config import create_random_forest_pipeline
from training.model_metrics import assess_educational_targets, evaluate_predictions
from training.synthetic.population_config import (
    DEFAULT_BASELINE_FRACTION,
    DEFAULT_POPULATION_SIZE,
    GENERATOR_VERSION,
    INDEPENDENT_STRESS_SEED,
    INDEPENDENT_STRESS_SIZE,
    MAIN_SEED,
)
from training.synthetic.population_generator import generate_independent_stress, generate_mixture
from training.sample_weights import STRONG_WEIGHTS, create_sample_weights
from training.synthetic.teacher import TEACHER_VERSION


MODEL_VERSION = "rf-teaching-v1"
DEFAULT_OUTPUT = PROJECT_ROOT / "artifacts" / MODEL_VERSION


def serialize_dataset(dataset: pd.DataFrame) -> tuple[pd.DataFrame, str]:
    """Use the release's CSV representation and read-back without saving datasets."""
    csv = dataset.to_csv(index=False, float_format="%.17g", lineterminator="\n")
    return pd.read_csv(StringIO(csv)), sha256(csv.encode("utf-8")).hexdigest()


def verify_evaluation_isolation(main: pd.DataFrame, stress: pd.DataFrame) -> None:
    main_features = pd.MultiIndex.from_frame(main.loc[:, list(FEATURE_COLUMNS)])
    stress_features = pd.MultiIndex.from_frame(stress.loc[:, list(FEATURE_COLUMNS)])
    if stress_features.has_duplicates or stress_features.isin(main_features).any():
        raise ValueError("Independent stress profiles overlap or contain duplicates.")


def save_teaching_package(pipeline: Pipeline, output: Path) -> TeachingModelMetadata:
    artifact = output / PACKAGED_MODEL_FILENAME
    with artifact.open("xb") as stream:
        joblib.dump(pipeline, stream, compress=3)

    estimator = pipeline.named_steps["regressor"]
    metadata = TeachingModelMetadata(
        metadata_schema_version="2.0",
        model_version=MODEL_VERSION,
        feature_schema_version=FEATURE_SCHEMA_VERSION,
        teacher_version=TEACHER_VERSION,
        artifact={
            "filename": PACKAGED_MODEL_FILENAME,
            "sha256": calculate_file_sha256(artifact),
            "size_bytes": artifact.stat().st_size,
        },
        environment=current_model_environment(),
        estimator={
            "family": "RandomForestRegressor",
            "n_estimators": estimator.n_estimators,
            "min_samples_leaf": estimator.min_samples_leaf,
            "max_features": estimator.max_features,
            "random_state": estimator.random_state,
            "tree_nodes": sum(tree.tree_.node_count for tree in estimator.estimators_),
            "weighting_strategy": "strong",
        },
        feature_columns=FEATURE_COLUMNS,
        encoded_feature_columns=ENCODED_FEATURE_COLUMNS,
        perturbation_reference_version=PERTURBATION_REFERENCE_VERSION,
    )
    with (output / MODEL_METADATA_FILENAME).open("x", encoding="utf-8") as stream:
        stream.write(metadata.model_dump_json(indent=2) + "\n")
    return metadata


def train(output: Path) -> dict:
    output = output.resolve()
    deployment_root = DEFAULT_MODEL_PACKAGE_DIR.parent.resolve()
    deployed = RuntimeConfig.from_environment().model_package_dir
    if output.is_relative_to(deployment_root) or output.is_relative_to(deployed):
        raise ValueError("Choose a new output directory outside the deployed model packages.")
    output.mkdir(parents=True, exist_ok=False)

    main, main_sha = serialize_dataset(build_dataset(generate_mixture(), sample_prefix="MAIN"))
    stress, stress_sha = serialize_dataset(
        build_dataset(generate_independent_stress(), sample_prefix="STRESS")
    )
    verify_evaluation_isolation(main, stress)
    splits = split_dataset(main)
    features, noisy_target = prepare_training_data(splits.train)
    weights = create_sample_weights(splits.train[TARGET_COLUMN])

    pipeline = create_random_forest_pipeline()
    started = perf_counter()
    pipeline.fit(features, noisy_target, regressor__sample_weight=weights.to_numpy(dtype=float))
    fit_seconds = perf_counter() - started
    print(f"Fitted {MODEL_VERSION} on {len(features):,} profiles in {fit_seconds:.2f} seconds.", flush=True)

    evaluation = {}
    for name, partition in (
        ("validation", splits.validation),
        ("test_mixture", splits.test),
        ("independent_stress", stress),
    ):
        evaluation_features, clean_target = extract_features_and_target(partition)
        metrics = evaluate_predictions(clean_target, pipeline.predict(evaluation_features))
        evaluation[name] = {"metrics": metrics, "educational_targets": assess_educational_targets(metrics)}

    metadata = save_teaching_package(pipeline, output)
    report = {
        "model_version": MODEL_VERSION,
        "meaning": "Fidelity to the synthetic teacher, not actuarial accuracy.",
        "generator_version": GENERATOR_VERSION,
        "teacher_version": TEACHER_VERSION,
        "population": {
            "main": DEFAULT_POPULATION_SIZE,
            "baseline_fraction": DEFAULT_BASELINE_FRACTION,
            "main_seed": MAIN_SEED,
            "independent_stress": INDEPENDENT_STRESS_SIZE,
            "stress_seed": INDEPENDENT_STRESS_SEED,
            "main_csv_sha256": main_sha,
            "stress_csv_sha256": stress_sha,
        },
        "split_seed": SPLIT_SEED,
        "training_samples": len(splits.train),
        "training_noise": {"seed": NOISE_SEED, "standard_deviation": LABEL_NOISE_STD},
        "training_weights": {band.value: weight for band, weight in STRONG_WEIGHTS.items()},
        "estimator": pipeline.named_steps["regressor"].get_params(),
        "artifact_sha256": metadata.artifact.sha256,
        "fit_seconds": fit_seconds,
        "evaluation": evaluation,
    }
    with (output / "evaluation.json").open("x", encoding="utf-8") as stream:
        json.dump(report, stream, indent=2)
        stream.write("\n")

    initialize_runtime(RuntimeConfig(output, MODEL_VERSION))
    return report


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--output", type=Path, default=DEFAULT_OUTPUT,
        help="New output directory outside model-package/ (default: artifacts/rf-teaching-v1).",
    )
    output = parser.parse_args().output
    report = train(output)
    for name, result in report["evaluation"].items():
        metrics = result["metrics"]
        print(
            f"{name}: n={metrics['samples']}, MAE={metrics['mae']:.4f}, "
            f"RMSE={metrics['rmse']:.4f}, R2={metrics['r2']:.4f}, "
            f"risk-band agreement={metrics['risk_band_agreement']:.2%}, "
            f"under-referrals={metrics['under_referral_count']}/{metrics['actual_referral_count']}"
        )
    print(f"Verified package and evaluation saved in {output.resolve()}")


if __name__ == "__main__":
    main()
