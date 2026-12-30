package com.insurance.onboarding.infrastructure.persistence.proposal;

import com.insurance.onboarding.domain.proposal
        .HealthDeclaration;

import com.insurance.onboarding.domain.proposal.risk
        .MedicalConditionCategory;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

@Embeddable
public class HealthEmbeddable {

    @Column(name = "height_cm")
    private BigDecimal heightCm;

    @Column(name = "weight_kg")
    private BigDecimal weightKg;

    @Column(name = "smoker")
    private Boolean smoker;

    @Column(name = "consumes_alcohol")
    private Boolean consumesAlcohol;

    @Column(name = "has_pre_existing_conditions")
    private Boolean hasPreExistingConditions;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(
            name = "condition_categories",
            columnDefinition = "jsonb",
            nullable = false
    )
    private Set<MedicalConditionCategory> conditionCategories =
            new HashSet<>();

    @Column(name = "pre_existing_conditions")
    private String preExistingConditions;

    @Column(name = "has_family_history")
    private Boolean hasFamilyHistory;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(
            name = "family_history_categories",
            columnDefinition = "jsonb",
            nullable = false
    )
    private Set<MedicalConditionCategory> familyHistoryCategories =
            new HashSet<>();

    @Column(name = "family_history")
    private String familyHistory;

    @Column(name = "takes_medication")
    private Boolean takesMedication;

    @Column(name = "medication_details")
    private String medicationDetails;

    protected HealthEmbeddable() {
    }

    public HealthEmbeddable(HealthDeclaration declaration) {
        this.heightCm = declaration.heightCm();
        this.weightKg = declaration.weightKg();
        this.smoker = declaration.smoker();
        this.consumesAlcohol = declaration.consumesAlcohol();
        this.hasPreExistingConditions = declaration.hasPreExistingConditions();
        this.conditionCategories = new HashSet<>(
                declaration.conditionCategories());

        this.preExistingConditions = declaration.preExistingConditions();
        this.hasFamilyHistory = declaration.hasFamilyHistory();
        this.familyHistoryCategories = new HashSet<>(
                        declaration.familyHistoryCategories());

        this.familyHistory = declaration.familyHistory();
        this.takesMedication = declaration.takesMedication();
        this.medicationDetails = declaration.medicationDetails();
    }

    public HealthDeclaration toDomain() {

        return new HealthDeclaration(
                heightCm,
                weightKg,
                smoker,
                consumesAlcohol,
                hasPreExistingConditions,
                conditionCategories,
                preExistingConditions,
                hasFamilyHistory,
                familyHistoryCategories,
                familyHistory,
                takesMedication,
                medicationDetails
        );
    }
}