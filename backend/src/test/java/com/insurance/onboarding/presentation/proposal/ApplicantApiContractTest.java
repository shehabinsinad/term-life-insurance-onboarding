package com.insurance.onboarding.presentation.proposal;

import com.insurance.onboarding.application.proposal.ProposalAccessService;
import com.insurance.onboarding.domain.proposal.ProposalRepository;
import java.util.Optional;
import java.util.UUID;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.insurance.onboarding.application.error.ApplicationErrorReason;
import com.insurance.onboarding.application.error.ApplicationRequestException;

import com.insurance.onboarding.application.offer.AcceptInsuranceOfferService;
import com.insurance.onboarding.application.offer.RejectInsuranceOfferService;
import com.insurance.onboarding.application.proposal.CreateDraftService;
import com.insurance.onboarding.application.proposal.ManageProposalService;
import com.insurance.onboarding.application.proposal.SubmitProposalService;
import com.insurance.onboarding.presentation.exception.GlobalExceptionHandler;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.insurance.onboarding.infrastructure.security.SecureApplicationReferenceGenerator;

class ApplicantApiContractTest {
    private static final UUID USER_ID = UUID.randomUUID();
    private static final String CURRENT = "/api/proposals/current";

    private static final String ACCEPT = CURRENT + "/offer/acceptance";

    private static final String REFERENCE_HEADER = "X-Application-Reference";

    private static final String REFERENCE = "synthetic-reference";

    private final ManageProposalService manage = mock(ManageProposalService.class);

    @Test
    void doesNotAcquireTheProposalLockWithoutAnAuthorizedReference() {
        var references = new SecureApplicationReferenceGenerator();
        var proposals = mock(ProposalRepository.class);
        var service = new ProposalAccessService(proposals);
        String unknownReference = references.generate();
        when(proposals.findOwnedId(unknownReference, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findAuthorizedProposalForUpdate(USER_ID, unknownReference))
                .isInstanceOfSatisfying(ApplicationRequestException.class,
                        failure -> assertThat(failure.reason()).isEqualTo(ApplicationErrorReason.PROPOSAL_NOT_FOUND));
        verify(proposals).findOwnedId(unknownReference, USER_ID);
        verifyNoMoreInteractions(proposals);
    }

    private final AcceptInsuranceOfferService acceptance = mock(AcceptInsuranceOfferService.class);

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ProposalController(
            mock(CreateDraftService.class), manage,
            mock(SubmitProposalService.class), mock(RejectInsuranceOfferService.class),
            acceptance, new StrictOfferAcceptanceParser()
    )).defaultRequest(get("/").principal(USER_ID::toString)).setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void shouldRejectLegacyEmptyBodyAndNonStringWithdrawalReasonFields() throws Exception {
        var request = post(CURRENT + "/withdrawal").header(REFERENCE_HEADER, REFERENCE)
                .contentType(MediaType.APPLICATION_JSON);
        mvc.perform(request).andExpect(status().isBadRequest());
        mvc.perform(request.content("{\"reasonCode\":\"OTHER\",\"otherReason\":42}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        verifyNoInteractions(manage);
    }

    @ParameterizedTest(name = "[{index}] {argumentsWithNames}")
    @ValueSource(strings = {"uq_open_proposal_owner", "unrelated_constraint"})
    void shouldDistinguishOpenAccountConstraintFromOtherPersistenceFailures(String constraint) throws Exception {
        var cause = mock(ConstraintViolationException.class);
        when(cause.getConstraintName()).thenReturn(constraint);
        when(manage.resume(USER_ID, REFERENCE)).thenThrow(new DataIntegrityViolationException(
                "Internal database details", new IllegalStateException("Wrapped cause", cause)
        ));
        boolean duplicate = !constraint.equals("unrelated_constraint");

        mvc.perform(get(CURRENT).header(REFERENCE_HEADER, REFERENCE))
                .andExpect(status().is(duplicate ? 409 : 500))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value(duplicate ? "ACCOUNT_OPEN_PROPOSAL" : "PERSISTENCE_ERROR"))
                .andExpect(jsonPath("$.message").value(duplicate ? ApplicationErrorReason.ACCOUNT_OPEN_PROPOSAL.message() : "Unable to save the application"));
    }

    @Test
    void shouldRequireExplicitConfirmationAtHttpBoundary() throws Exception {
        mvc.perform(post(ACCEPT).header(REFERENCE_HEADER, REFERENCE)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"termsAccepted\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value("OFFER_ACCEPTANCE_REQUIRED"))
                .andExpect(jsonPath("$.message").value("You must explicitly accept the insurance offer terms."));
        verifyNoInteractions(acceptance);
    }

    private final StrictOfferAcceptanceParser parser = new StrictOfferAcceptanceParser();

    @ParameterizedTest(name = "[{index}] {argumentsWithNames}")
    @ValueSource(strings = {
            "{\"termsAccepted\":false,\"termsAccepted\":true}",
            "{\"termsAccepted\":\"true\"}"
    })
    void shouldRejectInvalidOrAmbiguousJson(String body) {
        assertThatThrownBy(
                () -> parser.parse(body)
        ).isInstanceOfSatisfying(ApplicationRequestException.class,
                failure -> assertThat(failure.reason()).isEqualTo(ApplicationErrorReason.OFFER_ACCEPTANCE_REQUIRED));
    }

}
