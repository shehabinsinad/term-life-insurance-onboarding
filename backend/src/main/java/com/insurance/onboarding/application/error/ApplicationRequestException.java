package com.insurance.onboarding.application.error;

public final class ApplicationRequestException extends RuntimeException {
    private final ApplicationErrorReason reason;

    public ApplicationRequestException(ApplicationErrorReason reason) {
        super(reason.message());
        this.reason = reason;
    }

    public ApplicationErrorReason reason() {
        return reason;
    }
}
