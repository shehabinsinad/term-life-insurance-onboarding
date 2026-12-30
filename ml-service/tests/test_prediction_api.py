import math
from concurrent.futures import ThreadPoolExecutor
from threading import Event

import numpy as np
import pytest
from fastapi.testclient import TestClient

from app.config import RuntimeConfig
from app.prediction.features import to_feature_frame
from app.prediction.inference import InferenceError
from app.main import create_app
from app.prediction.perturbation_explainer import PerturbationExplainer
from app.api.schemas import RiskPrediction
from training.synthetic.demo_profiles import healthy_profile, medium_risk_profile, very_high_risk_profile


@pytest.fixture
def application(fitted_model_package):
    return create_app(RuntimeConfig(fitted_model_package[0], "rf-v3"))


@pytest.fixture
def client(application):
    with TestClient(application) as test_client:
        yield test_client


def request(profile):
    return {"feature_schema_version": "2.0", "features": profile.model_dump(mode="json")}


def test_health_and_readiness(client):
    health = client.get("/health")
    assert health.status_code == 200
    assert health.json() == {"status": "UP", "service": "term-life-underwriting-ml"}
    readiness = client.get("/ready")
    assert readiness.status_code == 200
    body = readiness.json()
    assert body["status"] == "READY"
    assert body["model_version"] == "rf-v3"
    assert body["feature_schema_version"] == "2.0"
    assert body["configured_explanation_method"] == "PERTURBATION"
    assert body["production_approved"] is False


@pytest.mark.parametrize("profile", [healthy_profile, medium_risk_profile, very_high_risk_profile])
def test_prediction_contract(client, application, profile):
    features = profile()
    response = client.post("/predict", json=request(features))
    assert response.status_code == 200
    assert response.headers["cache-control"] == "no-store"
    body = response.json()
    assert set(body) == {
        "risk_score", "raw_prediction", "model_version", "feature_schema_version",
        "explanation_method", "base_value", "key_factors", "other_factors_contribution",
    }
    model = application.state.runtime_resources.loaded_model.pipeline
    expected = float(model.predict(to_feature_frame([features]))[0])
    prediction = RiskPrediction.model_validate(body)
    assert prediction.raw_prediction == pytest.approx(expected)
    assert prediction.risk_score == pytest.approx(min(max(expected, 0.0), 100.0))
    assert prediction.model_version == "rf-v3"
    assert prediction.feature_schema_version == "2.0"
    assert prediction.explanation_method.value == "PERTURBATION"
    assert prediction.base_value is prediction.other_factors_contribution is None
    assert 1 <= len(prediction.key_factors) <= 5


@pytest.mark.parametrize(("raw", "bounded"), [(-2.5, 0.0), (103.2, 100.0)])
def test_prediction_clips_risk_score_but_preserves_raw_prediction(client, application, monkeypatch, raw, bounded):
    model = application.state.runtime_resources.loaded_model.pipeline
    monkeypatch.setattr(model, "predict", lambda frame: np.full(len(frame), raw))

    response = client.post("/predict", json=request(healthy_profile()))

    assert response.status_code == 200
    assert response.json()["raw_prediction"] == raw
    assert response.json()["risk_score"] == bounded


@pytest.mark.parametrize("change", ["old-schema", "missing", "wrong-type", "personal-data", "invalid-json"])
def test_rejects_invalid_request_without_calling_model(client, application, monkeypatch, change):
    def unexpected_prediction(*args, **kwargs):
        pytest.fail("Invalid input reached inference")

    monkeypatch.setattr(application.state.runtime_resources.inference_service, "predict", unexpected_prediction)
    payload = request(healthy_profile())
    if change == "old-schema":
        payload["feature_schema_version"] = "1.0"
    elif change == "missing":
        del payload["features"]["age"]
    elif change == "wrong-type":
        payload["features"]["smoker"] = "false"
    elif change == "personal-data":
        payload["features"]["full_name"] = "SYNTHETIC-PRIVATE-MARKER"

    if change == "invalid-json":
        response = client.post("/predict", content="{", headers={"content-type": "application/json"})
    else:
        response = client.post("/predict", json=payload)
    assert response.status_code == 422
    assert response.headers["cache-control"] == "no-store"
    assert "risk_score" not in response.json()
    assert "SYNTHETIC-PRIVATE-MARKER" not in response.text


@pytest.mark.parametrize("failure", ["numeric", "inference"])
def test_sanitizes_prediction_failures(client, application, monkeypatch, caplog, failure):
    service = application.state.runtime_resources.inference_service
    if failure == "numeric":
        monkeypatch.setattr(application.state.runtime_resources.loaded_model.pipeline,
                            "predict", lambda _: [float("nan")])
    else:
        def fail(_):
            raise InferenceError("SYNTHETIC-PRIVATE-MARKER")

        monkeypatch.setattr(service, "predict", fail)
    response = client.post("/predict", json=request(healthy_profile()))
    assert response.status_code == 500
    assert response.json() == {
        "code": "INFERENCE_FAILED", "message": "Unable to generate a valid risk prediction.",
    }
    assert "SYNTHETIC-PRIVATE-MARKER" not in caplog.text


def test_unavailable_runtime_returns_service_unavailable(client, application):
    application.state.runtime_resources = None
    assert client.get("/health").status_code == 200
    assert client.get("/ready").status_code == 503
    response = client.post("/predict", json=request(healthy_profile()))
    assert response.status_code == 503
    assert "risk_score" not in response.json()


def test_concurrent_prediction_is_busy_and_recovers(client, application, monkeypatch):
    service = application.state.runtime_resources.inference_service
    original = service.predict
    started, release = Event(), Event()

    def controlled(features):
        started.set()
        if not release.wait(timeout=10):
            raise InferenceError("Controlled test timeout")
        return original(features)

    monkeypatch.setattr(service, "predict", controlled)
    payload = request(healthy_profile())
    with ThreadPoolExecutor(max_workers=1) as executor:
        first = executor.submit(client.post, "/predict", json=payload)
        try:
            assert started.wait(timeout=5)
            assert client.get("/health").status_code == 200
            concurrent = client.post("/predict", json=payload)
            assert concurrent.status_code == 503
            assert concurrent.json()["code"] == "SERVICE_BUSY"
        finally:
            release.set()
        assert first.result(timeout=10).status_code == 200
    assert client.post("/predict", json=payload).status_code == 200


def test_perturbation_signs_ranking_and_repeatability():
    class ControlledEstimator:
        def predict(self, frame):
            return frame["age"].to_numpy(dtype=float) + 10.0 * frame["smoker"].to_numpy(dtype=float)

    profile = healthy_profile().model_copy(update={"smoker": True})
    estimator = ControlledEstimator()
    raw = float(estimator.predict(to_feature_frame([profile]))[0])
    explainer = PerturbationExplainer(estimator)
    first = explainer.explain(profile, raw)
    assert first == explainer.explain(profile, raw)
    factors = {factor.feature.value: factor.contribution for factor in first}
    assert factors["age"] == -10.0
    assert factors["smoker"] == 10.0
    assert len(factors) == len(first) <= 5
    magnitudes = [abs(value) for value in factors.values()]
    assert all(math.isfinite(value) for value in magnitudes)
    assert magnitudes == sorted(magnitudes, reverse=True)
