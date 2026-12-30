package com.insurance.onboarding.infrastructure.ml;

import com.insurance.onboarding.application.underwriting.MlRiskEstimationException;
import com.insurance.onboarding.application.underwriting.MlRiskFeatures;
import com.insurance.onboarding.application.underwriting.MlRiskPrediction;
import com.insurance.onboarding.application.underwriting.RiskEstimationGateway;
import com.insurance.onboarding.domain.underwriting.UnderwritingFailureReason;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import static com.insurance.onboarding.domain.underwriting
        .UnderwritingFailureReason.*;

/**
 * HTTP adapter for the Python ML risk estimation service.
 *
 * Performs one explicit prediction operation per gateway
 * invocation. Underwriting orchestration owns retries.
 *
 * The transport enforces an overall HTTP exchange deadline
 * and a bounded response body size.
 */
@Component
public final class PythonMlRiskClient implements RiskEstimationGateway {

    private static final Logger log =
            LoggerFactory.getLogger(PythonMlRiskClient.class);

    private final MlHttpTransport transport;
    private final JsonMapper jsonMapper;
    private final MlPredictionJsonDecoder decoder;
    private final URI predictionUri;

    public PythonMlRiskClient(
            MlHttpTransport transport,
            JsonMapper jsonMapper,
            MlPredictionJsonDecoder decoder,
            MlClientProperties properties
    ) {

        this.transport = Objects.requireNonNull(transport);
        this.jsonMapper = Objects.requireNonNull(jsonMapper);
        this.decoder = Objects.requireNonNull(decoder);

        Objects.requireNonNull(properties);

        this.predictionUri = URI.create(properties.baseUrl().toString())
                .resolve(MlApiContract.PREDICTION_PATH);
    }

    @Override
    public MlRiskPrediction estimate(MlRiskFeatures features) {

        Objects.requireNonNull(
                features,
                "ML risk features are required"
        );

        MlPredictionRequestDto request = MlPredictionRequestDto.from(features);

        // Serialize only the explicit wire DTO.
        byte[] requestBody = jsonMapper.writeValueAsBytes(request);

        if (log.isDebugEnabled()) {
            log.debug("Sending POST {} to FastAPI (feature schema {}; {} feature fields).",
                    predictionUri, request.featureSchemaVersion(),
                    MlPredictionRequestDto.FeaturesDto.class.getRecordComponents().length);
        }
        long startedAt = System.nanoTime();

        try {

            HttpResponse<byte[]> response = transport.postJson(
                    predictionUri,
                    requestBody
            );
            log.debug("FastAPI POST {} returned HTTP {} in {} ms.",
                    predictionUri.getPath(), response.statusCode(), elapsedMillis(startedAt));

            MlRiskPrediction prediction = readPrediction(response);

            if (prediction == null) {
                throw failure(NO_RESPONSE);
            }

            return prediction;

        } catch (MlRiskEstimationException exception) {
            logFailure(
                    exception.reason(),
                    startedAt
            );

            throw exception;

        } catch (InterruptedException exception) {
            /*
             * Interruption may indicate worker cancellation
             * or application shutdown. Do not initiate retries.
             */
            Thread.currentThread().interrupt();
            logInterruption(startedAt);

            throw new IllegalStateException(
                    "ML prediction request interrupted",
                    exception
            );

        } catch (IOException exception) {

            if (containsInterruption(exception)
                    || Thread.currentThread().isInterrupted()) {

                Thread.currentThread().interrupt();
                logInterruption(startedAt);

                throw new IllegalStateException(
                        "ML prediction request interrupted",
                        exception
                );
            }

            UnderwritingFailureReason reason = classifyTransportFailure(exception);
            logFailure(reason, startedAt);

            throw failure(reason);
        }
    }

    private MlRiskPrediction readPrediction(HttpResponse<byte[]> response) {

        int status = response.statusCode();

        if (status == 204) {
            throw failure(NO_RESPONSE);
        }

        if (status != 200) {
            throw classifyHttpStatus(status);
        }

        byte[] responseBody = response.body();

        if (responseBody == null || responseBody.length == 0) {
            throw failure(NO_RESPONSE);
        }

        /*
         * The transport already enforces this limit.
         * Retain the check as a defensive safeguard.
         */
        if (responseBody.length > MlApiContract.MAX_RESPONSE_BYTES) {
            throw failure(INVALID_RESPONSE);
        }

        if (new String(responseBody, StandardCharsets.UTF_8).isBlank()) {
            throw failure(NO_RESPONSE);
        }

        validateContentType(response);
        MlPredictionResponseDto responseDto = decoder.decode(responseBody);

        return responseDto.toApplicationPrediction();
    }

    private void validateContentType(HttpResponse<byte[]> response) {

        var contentTypes = response.headers()
                .allValues("Content-Type");

        if (contentTypes.size() != 1) {
            throw failure(INVALID_RESPONSE);
        }

        MediaType contentType;

        try {
            contentType = MediaType.parseMediaType(contentTypes.getFirst());

        } catch (InvalidMediaTypeException exception) {
            throw failure(INVALID_RESPONSE);
        }

        if (contentType.isWildcardType()
                || contentType.isWildcardSubtype()
                || !MediaType.APPLICATION_JSON
                .isCompatibleWith(contentType)) {

            throw failure(INVALID_RESPONSE);
        }
    }

    private MlRiskEstimationException classifyHttpStatus(int status) {

        if (status >= 500 || status == 429) {
            return failure(SERVICE_UNAVAILABLE);
        }

        return failure(INVALID_RESPONSE);
    }

    private UnderwritingFailureReason classifyTransportFailure(Throwable exception) {

        Throwable current = exception;

        while (current != null) {
            if (current instanceof MlResponseTooLargeException) {
                return INVALID_RESPONSE;
            }

            if (current instanceof HttpTimeoutException
                    || current instanceof SocketTimeoutException) {

                return TIMEOUT;
            }
            current = current.getCause();
        }
        return SERVICE_UNAVAILABLE;
    }

    private boolean containsInterruption(Throwable exception) {

        Throwable current = exception;

        while (current != null) {
            if (current instanceof InterruptedException) {
                return true;
            }

            if (current instanceof InterruptedIOException
                    && Thread.currentThread().isInterrupted()) {
                return true;
            }

            current = current.getCause();
        }

        return false;
    }

    private MlRiskEstimationException failure(UnderwritingFailureReason reason) {
        return new MlRiskEstimationException(reason);
    }

    private long elapsedMillis(long startedAt) {
        return TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startedAt
        );
    }

    private void logFailure(
            UnderwritingFailureReason reason,
            long startedAt
    ) {

        log.debug(
                "FastAPI prediction could not be read ({}; {} ms since sending).",
                reason,
                elapsedMillis(startedAt)
        );
    }

    private void logInterruption(long startedAt) {

        log.debug(
                "FastAPI request interrupted after {} ms.",
                elapsedMillis(startedAt)
        );
    }
}
