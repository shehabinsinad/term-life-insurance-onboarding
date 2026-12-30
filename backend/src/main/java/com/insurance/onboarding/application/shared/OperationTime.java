package com.insurance.onboarding.application.shared;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Provides persistence-compatible timestamps for
 * application lifecycle operations.
 *
 * Ensures operation timestamps do not precede
 * previously persisted aggregate timestamps.
 */
public final class OperationTime {

    private OperationTime() {}

    public static Instant now() {
        return normalize(Instant.now());
    }

    private static Instant normalize(Instant instant) {
        return Objects.requireNonNull(instant)
                .truncatedTo(ChronoUnit.MICROS);
    }

    public static Instant atLeast(
            Instant candidate,
            Instant previous
    ) {

        Objects.requireNonNull(candidate);
        Objects.requireNonNull(previous);

        Instant normalized = normalize(candidate);

        return normalized.isBefore(previous)
                ? previous
                : normalized;
    }

    public static Instant nowAtLeast(Instant previous) {
        return atLeast(
                Instant.now(),
                previous
        );
    }

    public static Instant nowAtLeast(
            Clock clock,
            Instant previous
    ) {

        Objects.requireNonNull(clock);

        return atLeast(
                clock.instant(),
                previous
        );
    }
}
