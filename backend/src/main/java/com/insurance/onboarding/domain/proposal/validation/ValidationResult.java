package com.insurance.onboarding.domain.proposal.validation;

import com.insurance.onboarding.domain.proposal.BodyMassIndex;
import com.insurance.onboarding.domain.shared.Age;

import java.util.List;

public record ValidationResult(
        List<ValidationError> errors,
        Age age,
        BodyMassIndex bodyMassIndex
) {
    public ValidationResult {
        errors = List.copyOf(errors);
    }

    public boolean isValid() {
        return errors.isEmpty();
    }
}