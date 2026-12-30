package com.insurance.onboarding.infrastructure.ml;

import com.insurance.onboarding.application.underwriting.MlRiskFeatures;
import com.insurance.onboarding.application.underwriting.MlRiskPrediction;

import com.insurance.onboarding.domain.proposal.risk.MedicalConditionCategory;
import com.insurance.onboarding.domain.proposal.risk.OccupationCategory;

import com.insurance.onboarding.infrastructure.ml.MlHttpTransport;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import com.insurance.onboarding.application.underwriting
        .MlPredictionValidator;

import com.insurance.onboarding.application.underwriting
        .ValidatedMlPrediction;

import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.MathContext;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Opt-in interoperability tests against the actual
 * packaged Python inference service.
 *
 * Not required for ordinary Java regression builds.
 */
@EnabledIfEnvironmentVariable(
        named = "RUN_ML_LIVE_TESTS",
        matches = "true"
)
class PythonMlLiveSmokeTest {

    private static final BigDecimal SCORE_TOLERANCE =
            new BigDecimal("0.00000001");

    @Test
    void shouldReproduceHealthyDemonstrationPrediction() {

        MlRiskFeatures features =
                new MlRiskFeatures(
                        30,

                        decimal("22.5"),

                        false,

                        false,

                        Set.of(),

                        Set.of(),

                        false,

                        OccupationCategory.OFFICE,

                        false,

                        false,

                        decimal("500000"),

                        decimal("500000").divide(
                                decimal("600000"),
                                MathContext.DECIMAL128
                        )
                );

        verifyPrediction(
                features,
                "10.627489205884174"
        );
    }

    @Test
    void shouldReproduceMediumRiskDemonstrationPrediction() {

        MlRiskFeatures features =
                new MlRiskFeatures(
                        44,

                        decimal("31"),

                        false,

                        true,

                        Set.of(
                                MedicalConditionCategory.DIABETES
                        ),

                        Set.of(
                                MedicalConditionCategory.DIABETES
                        ),

                        true,

                        OccupationCategory.LIGHT_MANUAL,

                        true,

                        false,

                        decimal("1000000"),

                        decimal("2")
                );

        verifyPrediction(
                features,
                "44.44099581508334"
        );
    }

    @Test
    void shouldReproduceVeryHighRiskDemonstrationPrediction() {

        MlRiskFeatures features =
                new MlRiskFeatures(
                        58,

                        decimal("38"),

                        true,

                        true,

                        Set.of(
                                MedicalConditionCategory.CARDIOVASCULAR,
                                MedicalConditionCategory.DIABETES
                        ),

                        Set.of(
                                MedicalConditionCategory.CARDIOVASCULAR
                        ),

                        true,

                        OccupationCategory.HEAVY_MANUAL,

                        false,

                        false,

                        decimal("1500000"),

                        decimal("12")
                );

        verifyPrediction(
                features,
                "91.98904330948157"
        );
    }

    private void verifyPrediction(
            MlRiskFeatures features,
            String expectedScore
    ) {

        String configuredUrl =
                System.getenv("ML_BASE_URL");

        URI baseUrl = URI.create(
                configuredUrl == null
                        ? "http://127.0.0.1:8000"
                        : configuredUrl
        );

        MlClientProperties properties =
                new MlClientProperties(
                        baseUrl,
                        Duration.ofSeconds(2),
                        Duration.ofSeconds(5),
                        "rf-v3"
                );

        MlClientConfiguration configuration =
                new MlClientConfiguration();

        JsonMapper jsonMapper =
                JsonMapper.builder().build();

        try (HttpClient httpClient =
                     configuration.mlHttpClient(properties)) {

            MlHttpTransport transport =
                    configuration.mlHttpTransport(
                            httpClient,
                            properties
                    );

            PythonMlRiskClient client =
                    new PythonMlRiskClient(

                            transport,

                            jsonMapper,

                            new MlPredictionJsonDecoder(
                                    jsonMapper
                            ),

                            properties
                    );

            MlRiskPrediction prediction =
                    client.estimate(features);

            MlPredictionValidator validator =
                    new MlPredictionValidator(
                            properties.expectedModelVersion()
                    );

            ValidatedMlPrediction validated =
                    validator.validate(prediction);

            assertThat(
                    validated.riskEstimation().modelVersion()
            ).isEqualTo("rf-v3");

            assertThat(prediction.modelVersion())
                    .isEqualTo("rf-v3");

            assertThat(prediction.featureSchemaVersion())
                    .isEqualTo("2.0");

            assertThat(prediction.explanationMethod())
                    .isEqualTo("PERTURBATION");

            BigDecimal scoreDifference =
                    prediction.riskScore()
                            .subtract(
                                    decimal(expectedScore)
                            )
                            .abs();

            assertThat(scoreDifference)
                    .isLessThanOrEqualTo(
                            SCORE_TOLERANCE
                    );

            assertThat(prediction.keyFactors())
                    .isNotEmpty();

            assertThat(prediction.keyFactors().size())
                    .isLessThanOrEqualTo(5);

            assertThat(prediction.baseValue())
                    .isNull();

            assertThat(prediction.otherFactorsContribution())
                    .isNull();

            System.out.printf(
                    "Live ML verification passed: model=%s, score=%s%n",
                    prediction.modelVersion(),
                    prediction.riskScore().toPlainString()
            );
        }
    }

    private BigDecimal decimal(String value) {

        return new BigDecimal(value);
    }
}