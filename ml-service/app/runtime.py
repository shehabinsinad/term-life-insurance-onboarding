import logging

from dataclasses import dataclass

from app.config import RuntimeConfig

from app.prediction.explanation_reference import PERTURBATION_REFERENCE
from app.prediction.inference import RiskInferenceService

from app.model_loading.model_loader import (
    LoadedModel,
    ModelLoadingError,
    load_model,
)

from app.api.schemas import RiskPrediction


logger = logging.getLogger(__name__)


@dataclass(frozen=True)
class RuntimeResources:

    loaded_model: LoadedModel

    inference_service: RiskInferenceService

    smoke_test_result: RiskPrediction


def initialize_runtime(
    config: RuntimeConfig,
) -> RuntimeResources:

    loaded_model = load_model(
        config
    )

    inference_service = RiskInferenceService(
        loaded_model
    )

    try:
        smoke_result = inference_service.predict(PERTURBATION_REFERENCE)
    except ModelLoadingError:

        raise

    except Exception as exc:

        raise ModelLoadingError(
            "Model startup smoke test failed."
        ) from exc

    logger.info(
        "Model startup smoke test passed: "
        "version=%s, explanation_method=%s",

        smoke_result.model_version,

        smoke_result.explanation_method.value,
    )

    return RuntimeResources(
        loaded_model=loaded_model,

        inference_service=inference_service,

        smoke_test_result=smoke_result,
    )