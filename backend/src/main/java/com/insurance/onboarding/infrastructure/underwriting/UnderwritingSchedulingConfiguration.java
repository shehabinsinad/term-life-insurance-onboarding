package com.insurance.onboarding.infrastructure.underwriting;

import com.insurance.onboarding.application.underwriting.UnderwritingRecoveryQuery;
import com.insurance.onboarding.application.underwriting.UnderwritingStateService;
import com.insurance.onboarding.infrastructure.ml.MlClientProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(prefix = "underwriting.recovery", name = "enabled", havingValue = "true")
public class UnderwritingSchedulingConfiguration {

    @Bean
    public UnderwritingRecoveryScheduler underwritingRecoveryScheduler(
            UnderwritingRecoveryQuery query,
            UnderwritingStateService stateService,
            Optional<ProposalValidatedEventListener> dispatcher,
            UnderwritingRecoveryProperties properties,
            MlClientProperties ml
    ) {
        // The response deadline includes connection establishment and body receipt.
        if (properties.interruptedAttemptThreshold().compareTo(ml.readTimeout().plus(Duration.ofSeconds(5))) < 0) {
            throw new IllegalArgumentException("Interrupted attempt threshold must exceed the ML deadline by at least 5 seconds");
        }
        return new UnderwritingRecoveryScheduler(query, stateService, dispatcher, properties, Clock.systemUTC());
    }
}
