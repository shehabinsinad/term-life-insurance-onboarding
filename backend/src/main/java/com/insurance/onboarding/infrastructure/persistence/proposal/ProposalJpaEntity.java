package com.insurance.onboarding.infrastructure.persistence.proposal;

import com.insurance.onboarding.domain.proposal.ApplicantDetails;
import com.insurance.onboarding.domain.proposal.ContactDetails;
import com.insurance.onboarding.domain.proposal.ProposalDetails;
import com.insurance.onboarding.domain.proposal.ProposalStatus;
import com.insurance.onboarding.domain.proposal.risk.SeriousMedicalDeclaration;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Persistence representation of a Proposal.
 * Kept separate from the domain aggregate so that
 * business behaviour remains independent of JPA.
 */
@Entity
@Table(name = "proposals")
public class ProposalJpaEntity {

    @Column(name = "owner_user_id", nullable = false, updatable = false)
    private UUID ownerUserId;

    @Column(name = "application_reference", nullable = false, updatable = false, length = 25)
    private String applicationReference;

    @Embedded
    private PersonalDetailsEmbeddable personalDetails;

    @Embedded
    private CoverageEmbeddable coverage;

    @Embedded
    private HealthEmbeddable health;

    @Embedded
    private LifestyleEmbeddable lifestyle;

    @Embedded
    private SeriousMedicalEmbeddable seriousMedical;

    @Embedded
    private ConsentEmbeddable consent;

    @Id
    private UUID id;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "normalized_name", length = 150, nullable = false)
    private String normalizedName;

    @Column(name = "phone_number", nullable = false, length = 10)
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ProposalStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // Prevents concurrent updates from silently overwriting each other.
    @Version
    private Long version;

    protected ProposalJpaEntity() {
        // Required by JPA.
    }

    public ProposalJpaEntity(
            UUID id,
            UUID ownerUserId,
            String applicationReference,
            String fullName,
            String email,
            String phoneNumber,
            ProposalStatus status,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.applicationReference = applicationReference;
        this.fullName = fullName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(
            String fullName,
            String email,
            String phoneNumber,
            ProposalStatus status,
            Instant updatedAt
    ) {
        this.fullName = fullName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.status = status;
        this.updatedAt = updatedAt;
    }

    public void updateNormalizedName(String normalizedName) {
        this.normalizedName = normalizedName;
    }

    public void updateDeclarations(ProposalDetails details) {

        this.personalDetails = new PersonalDetailsEmbeddable(
                details.applicantDetails());

        this.coverage = new CoverageEmbeddable(
                details.coverageRequirements());

        this.health = new HealthEmbeddable(
                details.healthDeclaration());

        this.seriousMedical = new SeriousMedicalEmbeddable(
                details.seriousMedicalDeclaration());

        this.lifestyle = new LifestyleEmbeddable(
                details.lifestyleDeclaration());

        this.consent = new ConsentEmbeddable(
                details.consentDeclaration());
    }

    public ProposalDetails getProposalDetails() {

        ContactDetails contactDetails = new ContactDetails(email, phoneNumber);

        // Hibernate may restore an entirely empty embedded
        // section as null when all its database columns are null.
        ApplicantDetails applicant = personalDetails == null
                ? new ApplicantDetails(fullName, contactDetails)
                : personalDetails.toDomain(fullName, contactDetails);

        return new ProposalDetails(
                applicant,
                coverage == null ? null : coverage.toDomain(),
                health == null ? null : health.toDomain(),
                lifestyle == null ? null : lifestyle.toDomain(),
                consent == null ? null : consent.toDomain(),
                seriousMedical == null
                        ? SeriousMedicalDeclaration.empty()
                        : seriousMedical.toDomain()
        );
    }

    public UUID getId() {
        return id;
    }

    public ProposalStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
