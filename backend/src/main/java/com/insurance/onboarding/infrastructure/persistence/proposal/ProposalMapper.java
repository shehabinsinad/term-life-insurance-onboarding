package com.insurance.onboarding.infrastructure.persistence.proposal;

import com.insurance.onboarding.domain.proposal.ApplicantDetails;
import java.util.Locale;
import com.insurance.onboarding.domain.proposal.Proposal;
import com.insurance.onboarding.domain.proposal.ProposalId;

import java.util.UUID;

/**
 * Translates between the business model and persistence model.
 * Mapping must not introduce new business decisions.
 */
final class ProposalMapper {

    private ProposalMapper() {}

    static ProposalJpaEntity toJpaEntity(Proposal proposal, UUID ownerUserId, String reference) {

        ApplicantDetails applicant = proposal.getApplicantDetails();

        ProposalJpaEntity entity = new ProposalJpaEntity(
                proposal.getId().value(),
                ownerUserId,
                reference,
                applicant.fullName(),
                applicant.contactDetails().email(),
                applicant.contactDetails().phoneNumber(),
                proposal.getStatus(),
                proposal.getCreatedAt(),
                proposal.getUpdatedAt()
        );

        populateDeclarationsAndIdentity(entity, proposal, applicant);
        return entity;
    }

    /**
     * Updates an existing managed persistence entity
     * without replacing its identity or JPA version.
     */
    static void updateJpaEntity(
            ProposalJpaEntity entity,
            Proposal proposal
    ) {

        ApplicantDetails applicant = proposal.getApplicantDetails();

        entity.update(
                applicant.fullName(),
                applicant.contactDetails().email(),
                applicant.contactDetails().phoneNumber(),
                proposal.getStatus(),
                proposal.getUpdatedAt()
        );

        populateDeclarationsAndIdentity(entity, proposal, applicant);
    }

    private static void populateDeclarationsAndIdentity(
            ProposalJpaEntity entity,
            Proposal proposal,
            ApplicantDetails applicant
    ) {
        entity.updateDeclarations(proposal.getDetails());
        entity.updateNormalizedName(
                applicant.fullName().strip().replaceAll("(?U)\\s+", " ").toLowerCase(Locale.ROOT)
        );
    }

    static Proposal toDomain(ProposalJpaEntity entity) {

        return Proposal.restore(
                new ProposalId(entity.getId()),
                entity.getProposalDetails(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
