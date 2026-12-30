package com.insurance.onboarding.domain.policy;

import java.time.LocalDate;

/**
 * Allocates a unique business identifier
 * for an issued policy.
 *
 * The allocation mechanism is provided
 * by infrastructure.
 */
public interface PolicyNumberGenerator {
    PolicyNumber next(LocalDate commencementDate);
}