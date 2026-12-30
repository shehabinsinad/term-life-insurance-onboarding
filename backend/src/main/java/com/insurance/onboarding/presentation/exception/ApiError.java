package com.insurance.onboarding.presentation.exception;

public record ApiError(
        String code,
        String message
) { }