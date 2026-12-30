package com.insurance.onboarding.infrastructure.ml;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;

/**
 * External configuration for the ML inference service.
 *
 * Invalid configuration fails during application startup
 * rather than during an underwriting request.
 */
@ConfigurationProperties(prefix = "underwriting.ml")
public record MlClientProperties(

        URI baseUrl,
        Duration connectTimeout,
        Duration readTimeout,
        String expectedModelVersion

) {

    public MlClientProperties {

        validateBaseUrl(baseUrl);

        validateTimeout(
                connectTimeout,
                "ML connection timeout"
        );

        validateTimeout(
                readTimeout,
                "ML read timeout"
        );

        Objects.requireNonNull(
                expectedModelVersion,
                "Expected ML model version is required"
        );

        if (expectedModelVersion.isBlank()
                || expectedModelVersion.length() > 100
                || !expectedModelVersion.equals(
                        expectedModelVersion.strip()
        )) {

            throw new IllegalArgumentException(
                    "Expected ML model version is invalid"
            );
        }
    }

    private static void validateBaseUrl(URI baseUrl) {

        Objects.requireNonNull(
                baseUrl,
                "ML service base URL is required"
        );

        String scheme = baseUrl.getScheme();

        if (!"http".equalsIgnoreCase(scheme)
                && !"https".equalsIgnoreCase(scheme)) {

            throw new IllegalArgumentException(
                    "ML service URL must use HTTP or HTTPS"
            );
        }

        if (baseUrl.getHost() == null
                || baseUrl.getUserInfo() != null
                || baseUrl.getQuery() != null
                || baseUrl.getFragment() != null) {

            throw new IllegalArgumentException(
                    "ML service base URL is invalid"
            );
        }

        String path = baseUrl.getPath();

        if (path != null
                && !path.isEmpty()
                && !"/".equals(path)) {

            throw new IllegalArgumentException(
                    "ML service base URL must not contain an endpoint path"
            );
        }

        int port = baseUrl.getPort();

        if (port == 0 || port > 65535) {
            throw new IllegalArgumentException(
                    "ML service port is invalid"
            );
        }
    }

    private static void validateTimeout(
            Duration timeout,
            String propertyName
    ) {

        Objects.requireNonNull(
                timeout,
                propertyName + " is required"
        );

        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException(
                    propertyName + " must be positive"
            );
        }
    }
}