package com.insurance.onboarding.infrastructure.underwriting;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.CountDownLatch;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.junit.jupiter.api.Test;


import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnderwritingDispatchSafeguardsTest {
    @Test
    void shouldRejectTasksWhenExecutorQueueIsFull()
            throws Exception {

        var properties =
                new UnderwritingExecutionProperties(true, 1, 5);

        var configuration =
                new UnderwritingExecutionConfiguration();

        ThreadPoolTaskExecutor executor =
                configuration.underwritingExecutor(properties);

        CountDownLatch workerStarted =
                new CountDownLatch(1);

        CountDownLatch releaseWorker =
                new CountDownLatch(1);

        executor.initialize();

        try {

            // Occupy the only worker.
            executor.execute(() -> {

                workerStarted.countDown();

                try {

                    releaseWorker.await(10, TimeUnit.SECONDS);

                } catch (InterruptedException exception) {

                    Thread.currentThread().interrupt();
                }
            });

            assertThat(
                    workerStarted.await(5, TimeUnit.SECONDS)
            ).isTrue();

            // Fill the single available queue slot.
            executor.execute(() -> { });

            assertThat(
                    executor.getThreadPoolExecutor()
                            .getQueue()
                            .size()
            ).isEqualTo(1);

            // The worker and queue are now occupied.
            assertThatThrownBy(
                    () -> executor.execute(() -> { })
            ).isInstanceOf(RejectedExecutionException.class);

        } finally {

            releaseWorker.countDown();

            executor.shutdown();
        }
    }
}
