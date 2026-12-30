package com.insurance.onboarding.infrastructure.ml;

import com.fasterxml.jackson.annotation.JsonProperty;

import com.insurance.onboarding.application.underwriting.MlRiskFeatures;
import com.insurance.onboarding.domain.proposal.risk.MedicalConditionCategory;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Explicit wire representation of the approved ML request.
 *
 * Only fields supported by feature schema 2.0 are
 * included in the external request.
 */
public record MlPredictionRequestDto(

        @JsonProperty("feature_schema_version")
        String featureSchemaVersion,

        @JsonProperty("features")
        FeaturesDto features

) {

    public static MlPredictionRequestDto from(MlRiskFeatures source) {

        Objects.requireNonNull(
                source,
                "ML risk features are required"
        );

        return new MlPredictionRequestDto(
                MlApiContract.FEATURE_SCHEMA_VERSION,
                FeaturesDto.from(source)
        );
    }

    @Override
    public String toString() {
        return "MlPredictionRequestDto[redacted]";
    }

    public record FeaturesDto(

            @JsonProperty("age")
            int age,

            @JsonProperty("bmi")
            BigDecimal bmi,

            @JsonProperty("smoker")
            boolean smoker,

            @JsonProperty("consumes_alcohol")
            boolean consumesAlcohol,

            @JsonProperty("medical_conditions")
            List<String> medicalConditions,

            @JsonProperty("family_history")
            List<String> familyHistory,

            @JsonProperty("takes_medication")
            boolean takesMedication,

            @JsonProperty("occupation_category")
            String occupationCategory,

            @JsonProperty("hazardous_activities")
            boolean hazardousActivities,

            @JsonProperty("high_risk_travel")
            boolean highRiskTravel,

            @JsonProperty("sum_assured")
            BigDecimal sumAssured,

            @JsonProperty("cover_to_income_ratio")
            BigDecimal coverToIncomeRatio

    ) {

        public FeaturesDto {

            medicalConditions = List.copyOf(medicalConditions);
            familyHistory = List.copyOf(familyHistory);
        }

        private static FeaturesDto from(MlRiskFeatures source) {

            return new FeaturesDto(
                    source.age(),
                    source.bmi(),
                    source.smoker(),
                    source.consumesAlcohol(),
                    categoryNames(source.medicalConditions()),
                    categoryNames(source.familyHistory()),
                    source.takesMedication(),
                    source.occupationCategory().name(),
                    source.hazardousActivities(),
                    source.highRiskTravel(),
                    source.sumAssured(),
                    source.coverToIncomeRatio()
            );
        }

        private static List<String> categoryNames(
                Set<MedicalConditionCategory> categories
        ) {

            return categories.stream()
                    .map(Enum::name)
                    .sorted()
                    .toList();
        }

        @Override
        public String toString() {
            return "FeaturesDto[redacted]";
        }
    }
}