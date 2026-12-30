from copy import deepcopy

import joblib
import pytest

from app.model_loading.artifact_integrity import calculate_file_sha256
from app.prediction.explanation_reference import PERTURBATION_REFERENCE, PERTURBATION_REFERENCE_VERSION
from app.prediction.features import FEATURE_COLUMNS, to_feature_frame
from app.model_loading.model_metadata import ModelMetadata
from app.prediction.preprocessing import ENCODED_FEATURE_COLUMNS
from app.model_loading.runtime_environment import current_model_environment
from app.api.schemas import FEATURE_SCHEMA_VERSION
from training.synthetic.demo_profiles import demonstration_profiles, healthy_profile
from training.model_config import create_random_forest_pipeline
from training.synthetic.teacher import teacher_score


@pytest.fixture
def valid_risk_features():
    return healthy_profile()


@pytest.fixture
def fitted_model_package(tmp_path):
    """Fit a small deterministic estimator with the legacy release metadata format."""
    profiles = list(demonstration_profiles().values())
    pipeline = create_random_forest_pipeline(n_estimators=5, n_jobs=1)
    pipeline.fit(to_feature_frame(profiles), [teacher_score(profile) for profile in profiles])

    package = tmp_path / "rf-v3"
    package.mkdir()
    artifact = package / "model.joblib"
    joblib.dump(pipeline, artifact, compress=3)
    estimator = pipeline.named_steps["regressor"]
    sample_metrics = {
        "samples": 100,
        "mae": 2.0,
        "rmse": 3.0,
        "r2": 0.97,
        "risk_band_agreement": 0.92,
        "decision_tier_agreement": 0.88,
        "under_referral_rate": 0.13,
        "false_referral_rate": 0.01,
        "educational_targets_met": False,
    }
    metadata = ModelMetadata.model_validate({
        "metadata_schema_version": "1.0",
        "model_version": "rf-v3",
        "feature_schema_version": FEATURE_SCHEMA_VERSION,
        "teacher_version": "1.0",
        "artifact": {
            "filename": "model.joblib",
            "sha256": calculate_file_sha256(artifact),
            "size_bytes": artifact.stat().st_size,
        },
        "environment": current_model_environment().model_dump(),
        "estimator": {
            "family": "RandomForestRegressor",
            "n_estimators": estimator.n_estimators,
            "min_samples_leaf": estimator.min_samples_leaf,
            "max_features": estimator.max_features,
            "random_state": estimator.random_state,
            "tree_nodes": sum(tree.tree_.node_count for tree in estimator.estimators_),
            "weighting_strategy": "uniform",
        },
        "feature_columns": FEATURE_COLUMNS,
        "encoded_feature_columns": ENCODED_FEATURE_COLUMNS,
        "explanation": {
            "default_method": "PERTURBATION",
            "supported_methods": ["PERTURBATION", "SHAP_TREE"],
            "perturbation_reference_version": PERTURBATION_REFERENCE_VERSION,
            "perturbation_reference": PERTURBATION_REFERENCE.model_dump(mode="json"),
            "maximum_key_factors": 5,
            "optional_shap_version": "0.54.1",
        },
        "evaluation": {
            "evaluation_stage": "COMPREHENSIVE_EVALUATION_COMPLETE",
            "test_mixture": sample_metrics,
            "independent_stress": deepcopy(sample_metrics),
            "monotonicity_pairs": 500,
            "material_violation_rate": 0.002,
            "all_demonstration_checks_passed": True,
            "all_educational_checks_passed": False,
            "deployment_scope": "SYNTHETIC_EDUCATIONAL_PROTOTYPE",
            "production_approved": False,
        },
        "provenance": dict.fromkeys([
            "source_dataset_sha256", "independent_stress_dataset_sha256",
            "selection_report_sha256", "holdout_report_sha256",
            "sensitivity_report_sha256", "explanation_benchmark_sha256",
        ], "a" * 64),
    })
    (package / "metadata.json").write_text(metadata.model_dump_json(indent=2), encoding="utf-8")
    return package, pipeline, metadata
