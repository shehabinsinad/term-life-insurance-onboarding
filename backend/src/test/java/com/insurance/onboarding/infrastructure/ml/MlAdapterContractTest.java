package com.insurance.onboarding.infrastructure.ml;

import com.insurance.onboarding.application.underwriting.MlPredictionValidator;
import com.insurance.onboarding.application.underwriting.MlRiskEstimationException;
import com.insurance.onboarding.application.underwriting.MlRiskFactor;
import com.insurance.onboarding.application.underwriting.MlRiskFeatures;
import com.insurance.onboarding.application.underwriting.MlRiskPrediction;
import com.insurance.onboarding.domain.proposal.risk.MedicalConditionCategory;
import com.insurance.onboarding.domain.proposal.risk.OccupationCategory;
import com.insurance.onboarding.domain.underwriting.UnderwritingFailureReason;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static com.insurance.onboarding.domain.underwriting.UnderwritingFailureReason.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MlAdapterContractTest {
    private static final int RESPONSE_LIMIT = 16_384;
    private static final byte[] REQUEST = "{}".getBytes(StandardCharsets.UTF_8);
    private static final String RESPONSE = """
            {
              "risk_score": 44.44099581508334, "raw_prediction": 44.44099581508334,
              "model_version": "rf-v3", "feature_schema_version": "2.0", "explanation_method": "PERTURBATION",
              "base_value": null, "other_factors_contribution": null,
              "key_factors": [{"feature": "medical_conditions", "contribution": 15.75},
                              {"feature": "bmi", "contribution": -8.04}]
            }
            """;

    private final JsonMapper json = JsonMapper.builder().build();
    private final MlPredictionValidator validator = new MlPredictionValidator("rf-v3");
    private final CountDownLatch releaseResponse = new CountDownLatch(1);
    private HttpServer server;
    private ExecutorService worker;
    private HttpClient httpClient;

    @BeforeEach
    void startsLocalHttpStub() throws IOException {
        worker = Executors.newCachedThreadPool();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(worker);
        server.start();
    }

    @AfterEach
    void shutsDownLocalHttpStub() {
        releaseResponse.countDown();
        if (server != null) {
            server.stop(0);
        }
        if (httpClient != null) {
            httpClient.shutdownNow();
        }
        if (worker != null) {
            worker.shutdownNow();
        }
    }

    @Test
    void sendsTheExactApprovedRiskFieldsAndDecodesSignedEvidence() {
        var captured = new AtomicReference<String>();
        respondWith(exchange -> {
            assertThat(exchange.getRequestMethod()).isEqualTo("POST");
            assertThat(exchange.getRequestHeaders().getFirst("Content-Type")).isEqualTo("application/json");
            captured.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            send(exchange, 200, RESPONSE);
        });

        var result = adapter(Duration.ofSeconds(5)).estimate(features());
        var wire = json.readTree(captured.get());
        assertThat(wire.size()).isEqualTo(2);
        assertThat(wire.path("feature_schema_version").asString()).isEqualTo("2.0");
        var approved = Set.of("age", "bmi", "smoker", "consumes_alcohol", "medical_conditions",
                "family_history", "takes_medication", "occupation_category", "hazardous_activities",
                "high_risk_travel", "sum_assured", "cover_to_income_ratio");
        var featureNode = wire.path("features");
        assertThat(featureNode.size()).isEqualTo(approved.size());
        for (String field : approved) {
            assertThat(featureNode.has(field)).as("approved feature %s", field).isTrue();
        }
        assertThat(featureNode.path("age").asInt()).isEqualTo(44);
        assertThat(featureNode.path("occupation_category").asString()).isEqualTo("LIGHT_MANUAL");
        assertThat(featureNode.path("medical_conditions").get(0).asString()).isEqualTo("DIABETES");
        assertThat(result.riskScore()).isEqualByComparingTo("44.44099581508334");
        assertThat(result.modelVersion()).isEqualTo("rf-v3");
        assertThat(result.featureSchemaVersion()).isEqualTo("2.0");
        assertThat(result.keyFactors()).containsExactly(
                new MlRiskFactor("medical_conditions", new BigDecimal("15.75")),
                new MlRiskFactor("bmi", new BigDecimal("-8.04")));
        assertThat(validator.validate(result).riskEstimation().score().value()).isEqualTo(44);
    }

    @Test
    void classifiesServiceUnavailabilityWithoutLeakingTheResponseOrRetrying() {
        var attempts = new AtomicInteger();
        respondWith(exchange -> {
            attempts.incrementAndGet();
            send(exchange, 503, "SYNTHETIC-PRIVATE-ERROR");
        });
        var adapter = adapter(Duration.ofSeconds(5));

        assertThatThrownBy(() -> adapter.estimate(features()))
                .hasMessage("ML risk estimation failed")
                .isInstanceOfSatisfying(MlRiskEstimationException.class,
                        failure -> assertThat(failure.reason()).isEqualTo(UnderwritingFailureReason.SERVICE_UNAVAILABLE));
        assertThat(attempts).hasValue(1);
    }

    @Test
    void keepsTheScoreBelowTheReferralBoundaryWithoutPrematureRounding() {
        var score = new BigDecimal("60.499999999999999999");
        var prediction = new MlRiskPrediction(score, score, "rf-v3", "2.0",
                "PERTURBATION", null, List.of(new MlRiskFactor("age", BigDecimal.ONE)), null);

        assertThat(validator.validate(prediction).riskEstimation().score().value()).isEqualTo(60);
    }

    @Test
    void rejectsAnIncompatibleFeatureSchema() {
        var score = new BigDecimal("44");
        var prediction = new MlRiskPrediction(score, score, "rf-v3", "1.0",
                "PERTURBATION", null, List.of(new MlRiskFactor("age", BigDecimal.ONE)), null);

        assertThatThrownBy(() -> validator.validate(prediction))
                .isInstanceOfSatisfying(MlRiskEstimationException.class,
                        failure -> assertThat(failure.reason()).isEqualTo(INVALID_RESPONSE));
    }

    @Test
    void stillReadsHistoricalTreeShapEvidence() {
        var prediction = new MlRiskPrediction(new BigDecimal("44"), new BigDecimal("44"), "rf-v3", "2.0",
                "SHAP_TREE", new BigDecimal("15"),
                List.of(new MlRiskFactor("medical_conditions", new BigDecimal("16")),
                        new MlRiskFactor("bmi", new BigDecimal("8")),
                        new MlRiskFactor("age", new BigDecimal("-2"))),
                new BigDecimal("7"));
        assertThat(validator.validate(prediction).riskEstimation().score().value()).isEqualTo(44);
    }

    @Test
    void abortsAResponseThatExceedsTheByteLimit() {
        respondWith(exchange -> send(exchange, 200, "x".repeat(RESPONSE_LIMIT + 1)));
        var transport = transport(Duration.ofSeconds(2));
        assertThatThrownBy(() -> transport.postJson(base().resolve("/predict"), REQUEST))
                .isInstanceOf(MlResponseTooLargeException.class);
    }

    @Test
    void timesOutEvenIfTheServerHasSentPartOfTheBody() {
        var partialBodySent = new CountDownLatch(1);
        respondWith(exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, 0);
                var output = exchange.getResponseBody();
                output.write('{');
                output.flush();
                partialBodySent.countDown();
                try {
                    releaseResponse.await(8, TimeUnit.SECONDS);
                } catch (InterruptedException failure) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        var transport = transport(Duration.ofSeconds(2));
        long started = System.nanoTime();
        assertThatThrownBy(() -> transport.postJson(base().resolve("/predict"), REQUEST))
                .isInstanceOf(HttpTimeoutException.class);
        assertThat(partialBodySent.getCount()).isZero();
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(6));
    }

    private void respondWith(HttpHandler handler) {
        server.createContext("/predict", handler);
    }

    private URI base() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    private PythonMlRiskClient adapter(Duration timeout) {
        var properties = new MlClientProperties(base(), Duration.ofSeconds(2), timeout, "rf-v3");
        return new PythonMlRiskClient(transport(timeout), json, new MlPredictionJsonDecoder(json), properties);
    }

    private MlHttpTransport transport(Duration timeout) {
        var properties = new MlClientProperties(base(), Duration.ofSeconds(2), timeout, "rf-v3");
        var configuration = new MlClientConfiguration();
        httpClient = configuration.mlHttpClient(properties);
        return configuration.mlHttpTransport(httpClient, properties);
    }

    private static void send(HttpExchange exchange, int status, String body) throws IOException {
        try (exchange) {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    private static MlRiskFeatures features() {
        return new MlRiskFeatures(44, new BigDecimal("31"), false, true,
                Set.of(MedicalConditionCategory.DIABETES), Set.of(MedicalConditionCategory.DIABETES), true,
                OccupationCategory.LIGHT_MANUAL, true, false, new BigDecimal("1000000"), new BigDecimal("2"));
    }
}
