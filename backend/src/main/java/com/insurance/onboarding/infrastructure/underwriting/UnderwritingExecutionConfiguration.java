package com.insurance.onboarding.infrastructure.underwriting;

import com.insurance.onboarding.application.underwriting.UnderwritingProcessingService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition
        .ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * Configures bounded background underwriting execution.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(

        prefix = "underwriting.execution",

        name = "enabled",

        havingValue = "true"
)
public class UnderwritingExecutionConfiguration {

    @Bean("underwritingExecutor")
    public ThreadPoolTaskExecutor underwritingExecutor(
            UnderwritingExecutionProperties properties
    ) {

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(properties.queueCapacity());
        executor.setThreadNamePrefix("underwriting-worker-");

        /*
         * Never execute rejected underwriting work
         * on the applicant submission thread.
         */
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());

        /*
         * Allow the current task a limited opportunity
         * to terminate during application shutdown.
         * Unstarted or interrupted tasks remain recoverable.
         */
        executor.setWaitForTasksToCompleteOnShutdown(false);
        executor.setAwaitTerminationSeconds(properties.shutdownAwaitSeconds());

        return executor;
    }

    @Bean
    public ProposalValidatedEventListener
    proposalValidatedEventListener(

            @Qualifier("underwritingExecutor")
            ThreadPoolTaskExecutor executor,
            UnderwritingProcessingService processingService

    ) {
        return new ProposalValidatedEventListener(
                executor,
                processingService
        );
    }
}