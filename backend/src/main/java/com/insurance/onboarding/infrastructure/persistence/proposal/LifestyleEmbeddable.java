package com.insurance.onboarding.infrastructure.persistence.proposal;

import com.insurance.onboarding.domain.proposal.LifestyleDeclaration;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class LifestyleEmbeddable {

    @Column(name = "has_hazardous_hobbies")
    private Boolean hasHazardousHobbies;

    @Column(name = "hazardous_hobbies", columnDefinition = "TEXT")
    private String hazardousHobbies;

    @Column(name = "travels_to_high_risk_countries")
    private Boolean travelsToHighRiskCountries;

    @Column(name = "travel_details", columnDefinition = "TEXT")
    private String travelDetails;

    @Column(name = "existing_life_cover")
    private BigDecimal existingLifeCover;

    protected LifestyleEmbeddable() {}

    public LifestyleEmbeddable(LifestyleDeclaration lifestyle) {
        this.hasHazardousHobbies = lifestyle.hasHazardousHobbies();
        this.hazardousHobbies = lifestyle.hazardousHobbies();
        this.travelsToHighRiskCountries =
                lifestyle.travelsToHighRiskCountries();
        this.travelDetails = lifestyle.travelDetails();
        this.existingLifeCover = lifestyle.existingLifeCover();
    }

    public LifestyleDeclaration toDomain() {
        return new LifestyleDeclaration(
                hasHazardousHobbies,
                hazardousHobbies,
                travelsToHighRiskCountries,
                travelDetails,
                existingLifeCover
        );
    }
}