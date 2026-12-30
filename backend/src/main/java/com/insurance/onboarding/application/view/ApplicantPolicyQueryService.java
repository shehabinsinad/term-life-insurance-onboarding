package com.insurance.onboarding.application.view;

import com.insurance.onboarding.application.error.ApplicationErrorReason;
import com.insurance.onboarding.application.error.ApplicationRequestException;
import com.insurance.onboarding.domain.policy.Policy;
import com.insurance.onboarding.domain.policy.PolicyNumber;
import com.insurance.onboarding.domain.policy.PolicyRepository;
import com.insurance.onboarding.domain.policy.PolicySummary;

import com.insurance.onboarding.domain.proposal.Proposal;
import com.insurance.onboarding.domain.proposal.ProposalStatus;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Reads issued contracts for an account or an already authorized proposal.
 */
@Service
public class ApplicantPolicyQueryService {

    private final PolicyRepository policyRepository;
    private final ApplicantPolicyMapper mapper;

    public ApplicantPolicyQueryService(
            PolicyRepository policyRepository,
            ApplicantPolicyMapper mapper
    ) {
        this.policyRepository = Objects.requireNonNull(policyRepository);
        this.mapper = Objects.requireNonNull(mapper);
    }

    @Transactional(readOnly = true)
    public List<PolicySummary> list(UUID userId) {
        return policyRepository.findOwnedSummaries(userId);
    }

    @Transactional(readOnly = true)
    public ApplicantPolicyDetails details(UUID userId, String number) {
        PolicyNumber policyNumber;
        try {
            policyNumber = new PolicyNumber(number);
        } catch (IllegalArgumentException invalidNumber) {
            throw notFound();
        }
        Policy policy = policyRepository.findOwnedByNumber(userId, policyNumber).orElseThrow(this::notFound);
        return new ApplicantPolicyDetails(policy.policyholderDetails().fullName(), mapper.map(policy));
    }

    private ApplicationRequestException notFound() {
        return new ApplicationRequestException(ApplicationErrorReason.POLICY_NOT_FOUND);
    }

    @Transactional(
            propagation = Propagation.MANDATORY,
            readOnly = true
    )
    public ApplicantPolicyView findFor(Proposal proposal) {

        Objects.requireNonNull(proposal);

        /*
         * A policy summary is available only
         * after successful policy issuance.
         */
        if (proposal.getStatus() != ProposalStatus.POLICY_ISSUED) {
            return null;
        }

        Policy policy = policyRepository.findByProposalId(
                proposal.getId()).orElseThrow(
                        () -> new IllegalStateException(
                                "Issued proposal is missing its policy"
                        )
                );

        if (!proposal.getId().equals(policy.proposalId())) {
            throw new IllegalStateException(
                    "Policy has inconsistent proposal association"
            );
        }
        return mapper.map(policy);
    }
}
