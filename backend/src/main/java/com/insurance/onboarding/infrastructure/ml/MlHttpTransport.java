package com.insurance.onboarding.infrastructure.ml;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Executes a single ML HTTP request with a bounded
 * response size and complete-response deadline.
 *
 * Does not perform application-level retries or
 * interpret underwriting decisions.
 */
public final class MlHttpTransport {

    private final HttpClient httpClient;
    private final Duration requestTimeout;
    private final int maximumResponseBytes;

    public MlHttpTransport(
            HttpClient httpClient,
            Duration requestTimeout,
            int maximumResponseBytes
    ) {

        this.httpClient = Objects.requireNonNull(httpClient);

        this.requestTimeout = Objects.requireNonNull(requestTimeout);

        if (requestTimeout.isZero() || requestTimeout.isNegative()) {
            throw new IllegalArgumentException(
                    "Request timeout must be positive"
            );
        }

        if (maximumResponseBytes <= 0) {
            throw new IllegalArgumentException(
                    "Maximum response size must be positive"
            );
        }

        this.maximumResponseBytes = maximumResponseBytes;
    }

    public HttpResponse<byte[]> postJson(
            URI uri,
            byte[] requestBody
    ) throws IOException, InterruptedException {

        Objects.requireNonNull(uri);
        Objects.requireNonNull(requestBody);

        HttpRequest request = HttpRequest.newBuilder(uri)
                        .timeout(requestTimeout)
                        .header(
                                "Content-Type",
                                "application/json"
                        )
                        .header(
                                "Accept",
                                "application/json"
                        )
                        .POST(
                                HttpRequest.BodyPublishers
                                        .ofByteArray(requestBody)
                        )
                        .build();

        long timeoutNanos = requestTimeout.toNanos();
        long startedAt = System.nanoTime();
        /*
         * The future completes only when the bounded
         * body subscriber receives the complete response.
         */
        var future = httpClient.sendAsync(
                request,
                responseInfo ->
                        new BoundedResponseBodySubscriber(maximumResponseBytes)
        );

        try {

            long elapsedNanos = System.nanoTime() - startedAt;
            long remainingNanos = timeoutNanos - elapsedNanos;

            if (remainingNanos <= 0) {
                throw new TimeoutException();
            }

            return future.get(
                    remainingNanos,
                    TimeUnit.NANOSECONDS
            );

        } catch (TimeoutException exception) {

            /*
             * Cancel the original HTTP future, not a
             * separate wrapper around that future.
             */
            future.cancel(true);

            throw new HttpTimeoutException(
                    "ML response deadline exceeded"
            );

        } catch (InterruptedException exception) {

            future.cancel(true);
            Thread.currentThread().interrupt();
            throw exception;

        } catch (ExecutionException exception) {

            Throwable cause = exception.getCause();

            while (cause instanceof CompletionException
                    && cause.getCause() != null) {
                cause = cause.getCause();
            }

            if (cause instanceof IOException ioException) {
                throw ioException;
            }

            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }

            if (cause instanceof Error error) {
                throw error;
            }

            throw new IOException(
                    "ML HTTP exchange failed",
                    cause
            );
        }
    }
}