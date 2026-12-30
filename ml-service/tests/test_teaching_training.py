import numpy as np
import pytest

from app.config import DEFAULT_MODEL_PACKAGE_DIR, RuntimeConfig
from app.prediction.features import to_feature_frame
from app.model_loading.model_loader import ModelLoadingError, load_model, load_model_metadata
from app.model_loading.model_metadata import TeachingModelMetadata
from app.runtime import initialize_runtime
from training.synthetic.demo_profiles import demonstration_profiles
from training.model_config import create_random_forest_pipeline
from training.model_metrics import evaluate_predictions
from training.score_policy import requires_referral
from training.train_model import MODEL_VERSION, save_teaching_package, train


def test_selected_forest_configuration():
    estimator = create_random_forest_pipeline().named_steps["regressor"]
    assert estimator.n_estimators == 300
    assert estimator.min_samples_leaf == 1
    assert estimator.max_features == 0.5
    assert estimator.random_state == 42
    assert estimator.n_jobs == -1
    assert estimator.bootstrap
    assert estimator.criterion == "squared_error"


def test_small_training_package_round_trip(fitted_model_package, tmp_path):
    _, pipeline, _ = fitted_model_package
    output = tmp_path / MODEL_VERSION
    output.mkdir()
    metadata = save_teaching_package(pipeline, output)
    assert isinstance(load_model_metadata(output), TeachingModelMetadata)
    assert metadata.estimator.n_estimators == 5

    runtime = initialize_runtime(RuntimeConfig(output, MODEL_VERSION))
    assert runtime.loaded_model.metadata == metadata
    assert runtime.smoke_test_result.model_version == MODEL_VERSION
    features = to_feature_frame(list(demonstration_profiles().values()))
    np.testing.assert_allclose(runtime.loaded_model.pipeline.predict(features), pipeline.predict(features))
    with pytest.raises(ModelLoadingError, match="Unexpected packaged model version"):
        load_model(RuntimeConfig(output, "rf-v3"))
    with pytest.raises(FileExistsError):
        save_teaching_package(pipeline, output)


def test_regression_and_decision_metrics():
    result = evaluate_predictions([10.0, 20.0, 30.0], [12.0, 18.0, 34.0])
    assert result["mae"] == pytest.approx(8 / 3)
    assert result["rmse"] == pytest.approx(np.sqrt(8))
    assert result["r2"] == pytest.approx(0.88)
    assert not requires_referral(60.49)
    assert requires_referral(60.5)
    referral = evaluate_predictions([81.0, 20.0], [60.49, 60.5])
    assert referral["under_referral_rate"] == 1.0
    assert referral["false_referral_rate"] == 1.0


@pytest.mark.parametrize("location", ["deployed", "existing"])
def test_protects_output_directory(location, tmp_path):
    if location == "deployed":
        destination = DEFAULT_MODEL_PACKAGE_DIR / "must-not-be-created"
        with pytest.raises(ValueError, match="outside"):
            train(destination)
        assert not destination.exists()
    else:
        with pytest.raises(FileExistsError):
            train(tmp_path)
        assert list(tmp_path.iterdir()) == []
