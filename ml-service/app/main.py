import logging
import os

from collections.abc import Callable
from contextlib import asynccontextmanager
from threading import Lock
from time import perf_counter

from fastapi import FastAPI, Request

from app.api.api_errors import (
    ApiError,
    error_response,
    register_exception_handlers,
)

from app.api.api_schemas import (
    ErrorResponse,
    HealthResponse,
    ReadinessResponse,
)

from app.config import RuntimeConfig

from app.prediction.inference import InferenceError

from app.runtime import (
    RuntimeResources,
    initialize_runtime,
)

from app.api.schemas import (
    ExplanationMethod,
    RiskPrediction,
    RiskRequest,
)


logger = logging.getLogger(__name__)


RuntimeInitializer = Callable[
    [RuntimeConfig],
    RuntimeResources,
]


def require_runtime(
    request: Request,
) -> RuntimeResources:

    resources = getattr(
        request.app.state,
        "runtime_resources",
        None,
    )

    if resources is None:

        raise ApiError(
            status_code=503,

            code="MODEL_NOT_READY",

            message="Risk inference is not available.",
        )

    return resources


def create_app(
    config: RuntimeConfig | None = None,

    runtime_initializer: RuntimeInitializer = (
        initialize_runtime
    ),
) -> FastAPI:

    @asynccontextmanager
    async def lifespan(application: FastAPI):
        level = logging.DEBUG if os.getenv("ML_LOG_LEVEL", "").upper() == "DEBUG" else logging.INFO
        logging.basicConfig(
            level=logging.INFO,
            format="%(asctime)s.%(msecs)03d | %(levelname)-5s | %(name)s | %(message)s",
            datefmt="%H:%M:%S",
        )
        logging.getLogger("app").setLevel(level)

        application.state.runtime_resources = None

        application.state.inference_lock = Lock()

        try:

            runtime_config = (
                config
                if config is not None
                else RuntimeConfig.from_environment()
            )

            resources = runtime_initializer(
                runtime_config
            )

        except Exception:

            # Startup fails rather than making an
            # unusable model available to callers.
            logger.error(
                "ML service initialization failed."
            )

            raise

        application.state.runtime_resources = (
            resources
        )

        metadata = resources.loaded_model.metadata
        logger.info(
            "Prediction service ready. Model %s, feature schema %s, %d raw and %d encoded columns.",
            metadata.model_version,
            metadata.feature_schema_version,
            len(metadata.feature_columns),
            len(metadata.encoded_feature_columns),
        )

        try:

            yield

        finally:

            application.state.runtime_resources = None

            logger.info(
                "ML service shutdown complete."
            )

    application = FastAPI(
        title="Term Life Underwriting ML Service",

        version="1.0.0",

        description=(
            "Synthetic educational risk estimation "
            "and explanation service. "
            "Not approved for production underwriting."
        ),

        lifespan=lifespan,

        debug=False,
    )

    application.state.runtime_resources = None

    register_exception_handlers(
        application
    )

    @application.middleware("http")
    async def privacy_response_middleware(
        request: Request,
        call_next,
    ):

        if request.method == "POST" and request.url.path == "/predict":
            logger.debug("POST /predict received.")

        try:

            response = await call_next(request)

        except Exception:

            logger.error(
                "Unexpected HTTP request processing failure."
            )

            response = error_response(
                status_code=500,
                code="INTERNAL_ERROR",
                message="Unable to process the request.",
            )

        response.headers[
            "Cache-Control"
        ] = "no-store"

        return response

    @application.get(
        "/health",

        response_model=HealthResponse,

        tags=["Service status"],
    )
    def health() -> HealthResponse:

        return HealthResponse(
            status="UP",

            service="term-life-underwriting-ml",
        )

    @application.get(
        "/ready",

        response_model=ReadinessResponse,

        responses={
            503: {
                "model": ErrorResponse,
            },
        },

        tags=["Service status"],
    )
    def ready(
        request: Request,
    ) -> ReadinessResponse:

        resources = require_runtime(
            request
        )

        metadata = (
            resources.loaded_model.metadata
        )

        return ReadinessResponse(
            status="READY",

            model_version=metadata.model_version,

            feature_schema_version=(
                metadata.feature_schema_version
            ),

            configured_explanation_method=ExplanationMethod.PERTURBATION,
            deployment_scope="SYNTHETIC_EDUCATIONAL_PROTOTYPE",
            production_approved=False,
        )

    @application.post(
        "/predict",

        response_model=RiskPrediction,

        responses={
            422: {
                "model": ErrorResponse,
            },

            500: {
                "model": ErrorResponse,
            },

            503: {
                "model": ErrorResponse,
            },
        },

        tags=["Risk inference"],
    )
    def predict(
        payload: RiskRequest,
        request: Request,
    ) -> RiskPrediction:

        logger.debug("Prediction request passed validation (feature schema %s).", payload.feature_schema_version)
        resources = require_runtime(
            request
        )

        inference_lock = (
            request.app.state.inference_lock
        )

        if not inference_lock.acquire(
            blocking=False
        ):

            logger.warning(
                "Risk inference rejected: service busy."
            )

            raise ApiError(
                status_code=503,

                code="SERVICE_BUSY",

                message=(
                    "Risk inference is temporarily busy."
                ),
            )

        started = perf_counter()

        try:

            prediction = (
                resources.inference_service.predict(
                    payload.features
                )
            )

            duration_ms = (
                perf_counter() - started
            ) * 1000

            logger.info(
                "Prediction ready for response in %.2f ms. Risk score %.2f/100. Model %s, schema %s, explanation %s.",
                duration_ms,
                prediction.risk_score,
                prediction.model_version,
                prediction.feature_schema_version,
                prediction.explanation_method.value,
            )

            return prediction

        except InferenceError:

            raise

        except MemoryError:

            # Do not attempt another expensive prediction.
            logger.error(
                "Risk inference resource failure."
            )

            raise ApiError(
                status_code=503,

                code="RESOURCE_UNAVAILABLE",

                message=(
                    "Risk inference is temporarily unavailable."
                ),
            ) from None

        except Exception as exc:

            # Sanitize unexpected inference failures.
            # Do not include exceptions or request inputs.
            logger.error(
                "Unexpected risk inference failure (%s).", type(exc).__name__
            )

            raise ApiError(
                status_code=500,

                code="INTERNAL_ERROR",

                message=(
                    "Unable to generate a valid "
                    "risk prediction."
                ),
            ) from None

        finally:

            inference_lock.release()

    return application


app = create_app()
