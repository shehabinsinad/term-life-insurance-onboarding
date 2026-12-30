package com.insurance.onboarding.domain.proposal;

import java.math.BigDecimal;

public record LifestyleDeclaration(
        Boolean hasHazardousHobbies,
        String hazardousHobbies,
        Boolean travelsToHighRiskCountries,
        String travelDetails,
        BigDecimal existingLifeCover
) { }