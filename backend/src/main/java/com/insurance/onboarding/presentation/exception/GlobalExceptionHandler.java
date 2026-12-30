package com.insurance.onboarding.presentation.exception;

import com.insurance.onboarding.application.error.ApplicationErrorReason;
import com.insurance.onboarding.application.error.ApplicationRequestException;

import com.insurance.onboarding.domain.offer.InvalidInsuranceOfferOperationException;
import com.insurance.onboarding.domain.proposal.InvalidProposalOperationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;

import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Centralizes HTTP exception handling for the
 * insurance onboarding application.
 *
 * Internal persistence details and unexpected
 * application errors must not be exposed to applicants.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleInvalidInput(
            IllegalArgumentException exception
    ) {

        return ResponseEntity.badRequest()
                .cacheControl(CacheControl.noStore())
                .body(new ApiError(
                        "INVALID_INPUT",
                        exception.getMessage()
                ));
    }

    @ExceptionHandler(ApplicationRequestException.class)
    public ResponseEntity<ApiError> handleApplicationRequest(ApplicationRequestException exception) {
        return applicationError(exception.reason());
    }

    private ResponseEntity<ApiError> applicationError(ApplicationErrorReason reason) {
        HttpStatus status = switch (reason) {
            case ACCOUNT_OPEN_PROPOSAL, EMAIL_ALREADY_REGISTERED -> HttpStatus.CONFLICT;
            case PROPOSAL_NOT_FOUND, POLICY_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case OFFER_ACCEPTANCE_REQUIRED -> HttpStatus.BAD_REQUEST;
        };
        return ResponseEntity.status(status)
                .cacheControl(CacheControl.noStore())
                .body(new ApiError(reason.name(), reason.message()));
    }

    /**
     * Distinguishes the open-application
     * constraints from unexpected persistence failures.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrityViolation(
            DataIntegrityViolationException exception
    ) {

        Throwable cause = exception;

        while (cause != null) {

            if (cause instanceof org.hibernate.exception.ConstraintViolationException constraint) {
                if ("uq_open_proposal_owner".equals(constraint.getConstraintName())) {
                    logger.info("New application blocked by the account open-application constraint.");
                    return applicationError(ApplicationErrorReason.ACCOUNT_OPEN_PROPOSAL);
                }
            }

            cause = cause.getCause();
        }

        logger.error("Unexpected database integrity violation");

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .cacheControl(CacheControl.noStore())
                .body(new ApiError(
                        "PERSISTENCE_ERROR",
                        "Unable to save the application"
                ));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiError> handleInvalidCredentials(BadCredentialsException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore())
                .body(new ApiError("INVALID_CREDENTIALS", exception.getMessage()));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleConcurrentUpdate(
            OptimisticLockingFailureException exception
    ) {

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .cacheControl(CacheControl.noStore())
                .body(new ApiError(
                        "CONCURRENT_UPDATE",
                        "Application changed. Reload it before trying again."
                ));
    }

    /**
     * Both domain operation exceptions map to HTTP 409.
     *
     * Distinct error codes allow the frontend to
     * distinguish proposal and insurance offer conflicts.
     */
    @ExceptionHandler({
            InvalidProposalOperationException.class,
            InvalidInsuranceOfferOperationException.class
    })
    public ResponseEntity<ApiError> handleInvalidOperation(
            RuntimeException exception
    ) {

        String errorCode =
                exception instanceof InvalidInsuranceOfferOperationException
                        ? "INVALID_INSURANCE_OFFER_OPERATION"
                        : "INVALID_PROPOSAL_OPERATION";

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .cacheControl(CacheControl.noStore())
                .body(new ApiError(
                        errorCode,
                        exception.getMessage()
                ));
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleLockConflict(
            PessimisticLockingFailureException exception
    ) {

        logger.warn("Concurrent proposal operation could not acquire a lock");

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .cacheControl(CacheControl.noStore())
                .body(new ApiError(
                        "CONCURRENT_UPDATE",
                        "Another application operation is in progress. "
                                + "Reload or try again."
                ));
    }

    /**
     * Handles unexpected internal state inconsistencies
     * without exposing exception details or sensitive data.
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiError> handleIllegalState(
            IllegalStateException exception
    ) {

        logger.error("Unexpected illegal application state");

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .cacheControl(CacheControl.noStore())
                .body(new ApiError(
                        "INTERNAL_ERROR",
                        "An unexpected error occurred. Please try again later."
                ));
    }

    /**
     * Returns a sanitized response for malformed JSON
     * or a missing required request body.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleMalformedRequest(
            HttpMessageNotReadableException exception
    ) {

        return ResponseEntity.badRequest()
                .cacheControl(CacheControl.noStore())
                .body(new ApiError(
                        "INVALID_REQUEST_BODY",
                        "The request body is missing "
                                + "or contains invalid JSON."
                ));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiError> handleMissingRequestHeader(
            MissingRequestHeaderException exception
    ) {

        return ResponseEntity.badRequest()
                .cacheControl(CacheControl.noStore())
                .body(new ApiError(
                        "MISSING_REQUEST_HEADER",
                        "A required request header is missing."
                ));
    }
}
