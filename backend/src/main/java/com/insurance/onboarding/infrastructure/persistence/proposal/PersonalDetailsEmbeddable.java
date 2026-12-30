package com.insurance.onboarding.infrastructure.persistence.proposal;

import com.insurance.onboarding.domain.proposal.ApplicantDetails;
import com.insurance.onboarding.domain.proposal.ContactDetails;
import com.insurance.onboarding.domain.proposal.risk
        .OccupationCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Persistence representation of additional personal details.
 * Embedded fields are stored in the owning proposals table.
 */
@Embeddable
public class PersonalDetailsEmbeddable {

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(length = 30)
    private String gender;

    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(length = 150)
    private String occupation;

    @Column(name = "annual_income")
    private BigDecimal annualIncome;

    @Enumerated(EnumType.STRING)
    @Column(name = "occupation_category", length = 30)
    private OccupationCategory occupationCategory;

    protected PersonalDetailsEmbeddable() {}

    public PersonalDetailsEmbeddable(ApplicantDetails details) {
        this.dateOfBirth = details.dateOfBirth();
        this.gender = details.gender();
        this.address = details.address();
        this.occupation = details.occupation();
        this.occupationCategory = details.occupationCategory();
        this.annualIncome = details.annualIncome();
    }

    public ApplicantDetails toDomain(
            String fullName,
            ContactDetails contactDetails
    ) {
        return new ApplicantDetails(
                fullName,
                contactDetails,
                dateOfBirth,
                gender,
                address,
                occupation,
                occupationCategory,
                annualIncome
        );
    }
}