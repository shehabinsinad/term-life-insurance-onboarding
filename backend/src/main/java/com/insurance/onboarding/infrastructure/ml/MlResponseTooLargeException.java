package com.insurance.onboarding.infrastructure.ml;

import java.io.IOException;

/**
 * Indicates that an ML response exceeded the
 * permitted response body size.
 */
public final class MlResponseTooLargeException extends IOException {
    public MlResponseTooLargeException() {
        super("ML response exceeded permitted size");
    }
}