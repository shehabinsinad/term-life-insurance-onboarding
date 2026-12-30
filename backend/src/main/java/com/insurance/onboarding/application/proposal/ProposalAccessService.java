package com.insurance.onboarding.application.proposal;

import com.insurance.onboarding.application.error.ApplicationErrorReason;
import com.insurance.onboarding.application.error.ApplicationRequestException;
import com.insurance.onboarding.domain.proposal.Proposal;
import com.insurance.onboarding.domain.proposal.ProposalId;
import com.insurance.onboarding.domain.proposal.ProposalRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProposalAccessService {
    private static final Logger log = LoggerFactory.getLogger(ProposalAccessService.class);
    private final ProposalRepository proposals;

    public ProposalAccessService(ProposalRepository proposals) {
        this.proposals = proposals;
    }

    public Proposal findAuthorizedProposal(UUID userId, String reference) {
        return proposals.findById(requireOwnedId(userId, reference))
                .orElseThrow(this::notFound);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Proposal findAuthorizedProposalForUpdate(UUID userId, String reference) {
        return proposals.findByIdForUpdate(requireOwnedId(userId, reference))
                .orElseThrow(this::notFound);
    }

    private ProposalId requireOwnedId(UUID userId, String reference) {
        if (reference == null || !reference.strip().matches("TL-[A-Za-z0-9_-]{22}")) {
            throw notFound();
        }
        return proposals.findOwnedId(reference.strip(), userId).orElseThrow(this::notFound);
    }

    private ApplicationRequestException notFound() {
        log.debug("Application lookup rejected because no matching proposal is owned by the signed-in account.");
        return new ApplicationRequestException(ApplicationErrorReason.PROPOSAL_NOT_FOUND);
    }
}
