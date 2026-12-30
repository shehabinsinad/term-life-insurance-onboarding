package com.insurance.onboarding.application.underwriting;

import com.insurance.onboarding.domain.underwriting.UnderwritingFailureReason;

import java.util.Objects;

/**
 * Indicates that a usable ML risk prediction could not
 * be obtained.
 *
 * Messages are intentionally generic and must not contain
 * external response bodies or applicant information.
 */
public final class MlRiskEstimationException extends RuntimeException {

    private final UnderwritingFailureReason reason;

    public MlRiskEstimationException(UnderwritingFailureReason reason) {

        super("ML risk estimation failed");
        this.reason = Objects.requireNonNull(
                reason,
                "Underwriting failure reason is required"
        );
    }

    public UnderwritingFailureReason reason() {
        return reason;
    }
}