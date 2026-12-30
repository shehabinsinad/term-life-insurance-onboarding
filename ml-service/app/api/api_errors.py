import logging

from fastapi import FastAPI, Request

from fastapi.exceptions import (
    RequestValidationError,
    ResponseValidationError,
)

from fastapi.responses import JSONResponse

from app.api.api_schemas import ErrorResponse

from app.prediction.inference import InferenceError


logger = logging.getLogger(__name__)


class ApiError(RuntimeError):

    def __init__(
        self,
        status_code: int,
        code: str,
        message: str,
    ) -> None:

        super().__init__(message)

        self.status_code = status_code

        self.code = code

        self.message = message


def error_response(
    status_code: int,
    code: str,
    message: str,
) -> JSONResponse:

    payload = ErrorResponse(
        code=code,
        message=message,
    )

    return JSONResponse(
        status_code=status_code,

        content=payload.model_dump(
            mode="json"
        ),

        headers={
            "Cache-Control": "no-store",
        },
    )


def register_exception_handlers(
    app: FastAPI,
) -> None:

    @app.exception_handler(ApiError)
    async def handle_api_error(
        request: Request,
        exc: ApiError,
    ) -> JSONResponse:

        return error_response(
            exc.status_code,
            exc.code,
            exc.message,
        )

    @app.exception_handler(RequestValidationError)
    async def handle_request_validation_error(
        request: Request,
        exc: RequestValidationError,
    ) -> JSONResponse:

        # Do not log the request body, validation errors
        # or rejected input values.
        logger.warning(
            "Request validation failed. Returning HTTP 422."
        )

        return error_response(
            422,

            "INVALID_REQUEST",

            "Request does not satisfy "
            "the risk feature contract.",
        )

    @app.exception_handler(InferenceError)
    async def handle_inference_error(
        request: Request,
        exc: InferenceError,
    ) -> JSONResponse:

        logger.error(
            "Risk prediction could not be produced (%s).", type(exc.__cause__ or exc).__name__
        )

        return error_response(
            500,

            "INFERENCE_FAILED",

            "Unable to generate a valid "
            "risk prediction.",
        )

    @app.exception_handler(ResponseValidationError)
    async def handle_response_validation_error(
        request: Request,
        exc: ResponseValidationError,
    ) -> JSONResponse:

        logger.error(
            "Prediction response did not satisfy the response contract. Returning HTTP 500."
        )

        return error_response(
            500,

            "INVALID_RESPONSE",

            "Unable to generate a valid "
            "risk prediction.",
        )
