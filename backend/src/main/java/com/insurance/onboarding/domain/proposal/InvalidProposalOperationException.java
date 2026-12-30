package com.insurance.onboarding.domain.proposal;

public class InvalidProposalOperationException extends IllegalStateException {

    public InvalidProposalOperationException(String message) {
        super(message);
    }
}