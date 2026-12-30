package com.insurance.onboarding.infrastructure.ml;

import com.insurance.onboarding.application.underwriting
        .MlPredictionValidator;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;

/**
 * Configures the dedicated HTTP client used for
 * communicating with the Python ML inference service.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MlClientProperties.class)
public class MlClientConfiguration {

    @Bean
    public MlPredictionValidator mlPredictionValidator(MlClientProperties properties) {
        return new MlPredictionValidator(
                properties.expectedModelVersion()
        );
    }

    @Bean(destroyMethod = "shutdownNow")
    public HttpClient mlHttpClient(MlClientProperties properties) {

        return HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
    }

    @Bean
    public MlHttpTransport mlHttpTransport(
            HttpClient mlHttpClient,
            MlClientProperties properties
    ) {
        return new MlHttpTransport(
                mlHttpClient,
                properties.readTimeout(),
                16 * 1024
        );
    }
}