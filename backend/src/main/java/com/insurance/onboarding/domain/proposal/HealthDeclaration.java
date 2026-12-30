package com.insurance.onboarding.domain.proposal;

import com.insurance.onboarding.domain.proposal.risk
        .MedicalConditionCategory;

import java.math.BigDecimal;
import java.util.Set;

public record HealthDeclaration(

        BigDecimal heightCm,
        BigDecimal weightKg,

        Boolean smoker,
        Boolean consumesAlcohol,

        Boolean hasPreExistingConditions,
        Set<MedicalConditionCategory> conditionCategories,
        String preExistingConditions,

        Boolean hasFamilyHistory,
        Set<MedicalConditionCategory> familyHistoryCategories,
        String familyHistory,

        Boolean takesMedication,
        String medicationDetails

) {

    public HealthDeclaration {

        conditionCategories = conditionCategories == null
                ? Set.of()
                : Set.copyOf(conditionCategories);

        familyHistoryCategories = familyHistoryCategories == null
                ? Set.of()
                : Set.copyOf(familyHistoryCategories);
    }

    public static HealthDeclaration empty() {

        return new HealthDeclaration(
                null,
                null,
                null,
                null,
                null,
                Set.of(),
                null,
                null,
                Set.of(),
                null,
                null,
                null
        );
    }
}