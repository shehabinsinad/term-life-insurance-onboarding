import ast
import hashlib
import json
import os
from pathlib import Path

import pytest

from app.config import DEFAULT_MODEL_PACKAGE_DIR, RuntimeConfig
from app.model_loading.model_loader import ModelLoadingError, load_model
from app.runtime import initialize_runtime


def test_loads_compatible_package(fitted_model_package):
    directory, _, metadata = fitted_model_package
    model = load_model(RuntimeConfig(directory, "rf-v3"))
    assert model.metadata == metadata
    assert model.metadata.feature_schema_version == "2.0"
    assert model.metadata.estimator.n_estimators == 5


@pytest.mark.parametrize("change", ["missing", "shortened", "same-size", "traversal"])
def test_rejects_untrusted_artifact_before_deserialization(fitted_model_package, monkeypatch, change):
    directory, _, _ = fitted_model_package
    artifact = directory / "model.joblib"
    metadata = directory / "metadata.json"
    if change == "missing":
        artifact.unlink()
        reason = "missing"
    elif change == "traversal":
        payload = json.loads(metadata.read_text(encoding="utf-8"))
        payload["artifact"]["filename"] = "../model.joblib"
        metadata.write_text(json.dumps(payload), encoding="utf-8")
        reason = "Invalid model metadata"
    else:
        content = bytearray(artifact.read_bytes())
        if change == "same-size":
            content[-1] ^= 1
            reason = "checksum mismatch"
        else:
            content.pop()
            reason = "size mismatch"
        artifact.write_bytes(content)

    def forbidden_load(*args, **kwargs):
        pytest.fail("An untrusted artifact must never be deserialized")

    monkeypatch.setattr("app.model_loading.model_loader.joblib.load", forbidden_load)
    with pytest.raises(ModelLoadingError) as error:
        load_model(RuntimeConfig(directory, "rf-v3"))
    assert reason in (str(error.value) + " " + str(error.value.__cause__))


@pytest.mark.parametrize("change", ["model", "schema", "feature-order", "environment"])
def test_rejects_incompatible_metadata(fitted_model_package, monkeypatch, change):
    directory, _, _ = fitted_model_package
    path = directory / "metadata.json"
    payload = json.loads(path.read_text(encoding="utf-8"))
    expected_version = "rf-v3"
    if change == "model":
        expected_version = "rf-v4"
    elif change == "schema":
        payload["feature_schema_version"] = "1.0"
    elif change == "feature-order":
        payload["feature_columns"].reverse()
    else:
        payload["environment"]["scikit_learn"] = "incompatible-version"
    path.write_text(json.dumps(payload), encoding="utf-8")

    def forbidden_load(*args, **kwargs):
        pytest.fail("Incompatible metadata must be rejected before deserialization")

    monkeypatch.setattr("app.model_loading.model_loader.joblib.load", forbidden_load)
    with pytest.raises(ModelLoadingError):
        load_model(RuntimeConfig(directory, expected_version))


def test_runtime_configuration_defaults_to_frozen_perturbation():
    config = RuntimeConfig.from_environment({})
    assert config.model_package_dir == DEFAULT_MODEL_PACKAGE_DIR
    assert config.expected_model_version == "rf-v3"
    with pytest.raises(ValueError, match="SHAP_TREE is retired"):
        RuntimeConfig.from_environment({"ML_EXPLANATION_METHOD": "SHAP_TREE"})


def test_runtime_does_not_import_offline_training():
    runtime = Path(__file__).resolve().parents[1] / "app"
    for path in runtime.rglob("*.py"):
        tree = ast.parse(path.read_text(encoding="utf-8"))
        for node in ast.walk(tree):
            if isinstance(node, ast.Import):
                assert all(alias.name.split(".")[0] != "training" for alias in node.names), path.name
            elif isinstance(node, ast.ImportFrom):
                assert (node.module or "").split(".")[0] != "training", path.name


@pytest.mark.skipif(
    os.getenv("RUN_RF_V3_RELEASE_TEST") != "true",
    reason="Frozen rf-v3 verification requires RUN_RF_V3_RELEASE_TEST=true and the local release",
)
def test_existing_rf_v3_release():
    for filename, expected in {
        "model.joblib": "9a7db31213f3211201c4143931b81e58648fd5bac1859fe34b6ef64dca3167d6",
        "metadata.json": "34037b8ec133a64aced7b941e693b64f1a0a7d1bea52cb704bfb4f76a6f8c290",
    }.items():
        with (DEFAULT_MODEL_PACKAGE_DIR / filename).open("rb") as stream:
            assert hashlib.file_digest(stream, "sha256").hexdigest() == expected
    runtime = initialize_runtime(RuntimeConfig(DEFAULT_MODEL_PACKAGE_DIR, "rf-v3"))
    prediction = runtime.smoke_test_result
    assert runtime.loaded_model.metadata.estimator.n_estimators == 300
    assert prediction.model_version == "rf-v3"
    assert prediction.feature_schema_version == "2.0"
    assert prediction.risk_score == pytest.approx(12.702046126796075)
