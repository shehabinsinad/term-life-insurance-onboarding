package com.insurance.onboarding.application.proposal;

import com.insurance.onboarding.domain.proposal
        .ApplicantInputRules;
import com.insurance.onboarding.domain.proposal.validation
        .ProposalValidator;
import com.insurance.onboarding.domain.proposal.validation
        .RawProposalInput;
import com.insurance.onboarding.domain.proposal.validation
        .ValidationResult;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
public class ProposalValidationService {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Asia/Kolkata");

    private final ProposalValidator validator =
            new ProposalValidator();

    /**
     * Evaluates independent business rules without
     * accessing proposal persistence.
     */
    public ValidationResult validateBusinessRules(
            RawProposalInput input,
            LocalDate assessmentDate
    ) {
        return validator.validate(input, assessmentDate);
    }

    boolean hasUsableIdentity(
            RawProposalInput.RawApplicantDetails applicant,
            LocalDate assessmentDate
    ) {

        return ApplicantInputRules.isValidName(applicant.fullName())
                && ApplicantInputRules.isValidEmail(applicant.email())
                && ApplicantInputRules.isValidPhone(applicant.phoneNumber())
                && ApplicantInputRules.isValidDateOfBirth(applicant.dateOfBirth(), assessmentDate);
    }

    static LocalDate assessmentDate(Instant time) {
        return time.atZone(BUSINESS_ZONE).toLocalDate();
    }
}
