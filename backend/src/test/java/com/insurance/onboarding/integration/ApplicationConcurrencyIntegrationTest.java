package com.insurance.onboarding.integration;

import static org.junit.jupiter.api.Assertions.*;

import com.insurance.onboarding.application.offer.AcceptInsuranceOfferCommand;
import com.insurance.onboarding.application.offer.AcceptInsuranceOfferService;
import com.insurance.onboarding.application.proposal.CreateDraftCommand;
import com.insurance.onboarding.application.proposal.SubmitProposalService;
import com.insurance.onboarding.application.shared.OperationTime;
import com.insurance.onboarding.application.underwriting.*;
import com.insurance.onboarding.domain.offer.*;
import com.insurance.onboarding.domain.policy.Policy;
import com.insurance.onboarding.domain.policy.PolicyRepository;
import com.insurance.onboarding.domain.proposal.*;
import com.insurance.onboarding.domain.underwriting.CoverageExclusion;
import com.insurance.onboarding.domain.underwriting.UnderwritingCaseRepository;
import com.insurance.onboarding.domain.underwriting.UnderwritingDecisionPolicy;
import com.insurance.onboarding.integration.support.ProposalTestData;
import com.insurance.onboarding.integration.support.TestDatabaseCleaner;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import com.insurance.onboarding.application.auth.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApplicationConcurrencyIntegrationTest {
    @Autowired
    private AcceptInsuranceOfferService acceptInsuranceOfferService;

    @Autowired
    private PolicyRepository policyRepository;

    @Autowired
    private UnderwritingProcessingService processingService;

    @MockitoBean
    private RiskEstimationGateway riskGateway;

    @Autowired
    private UnderwritingStateService stateService;

    @Autowired
    private SubmitProposalService submitProposalService;

    @Autowired
    private UnderwritingCaseRepository caseRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private InsuranceOfferRepository offerRepository;

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    private final HttpClient policyApiHttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                    .build();

    /**
     * Tests share the isolated PostgreSQL test database.
     * Clear dependent records before deleting proposals.
     */
    @Autowired
    private AuthService auth;

    private AuthService.Session account;

    @BeforeEach
    void resetTestDatabase() throws Exception {
        TestDatabaseCleaner.clean(dataSource, jdbcTemplate);
        account = auth.register("Synthetic Account", "owner@example.test", "test-password-123");
    }

    private final MlPredictionValidator predictionValidator = new MlPredictionValidator("rf-v3");

    private final UnderwritingDecisionPolicy decisionPolicy = new UnderwritingDecisionPolicy();

    private static final String BASE_PATH = "/api/proposals";

    private static final String REFERENCE_HEADER = "X-Application-Reference";

    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Test
    void shouldCompleteOnlyOneInferenceForConcurrentDispatch() throws Exception {
        var proposalId = createValidatedProposal();
        when(riskGateway.estimate(any())).thenAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            assertThat(storedStatus(proposalId)).isEqualTo("UNDER_UNDERWRITING");
            assertThat(storedAttemptCount(proposalId)).isEqualTo(1);
            assertThat(attemptHistoryCount(proposalId)).isEqualTo(1);
            assertThat(offerCount(proposalId)).isZero();
            return aiPrediction("20");
        });

        Callable<Boolean> dispatch = () -> {
            processingService.process(proposalId);
            return true;
        };
        runConcurrently(dispatch, dispatch);

        assertThat(storedStatus(proposalId)).isEqualTo("ACCEPTED");
        assertThat(caseRepository.findByProposalId(proposalId).orElseThrow().isCompleted()).isTrue();
        assertThat(offerCount(proposalId)).isEqualTo(1);
        assertThat(eventCount(proposalId, "UNDERWRITING_ASSESSMENT_COMPLETED")).isEqualTo(1);
        assertThat(eventCount(proposalId, "INSURANCE_OFFER_CREATED")).isEqualTo(1);
        verify(riskGateway).estimate(any());
    }

    @Test
    void shouldReturnSamePolicyForConcurrentHttpAcceptance()
            throws Exception {
        var fixture = createAcceptedFixture(
                        "20",
                        Set.of()
                );

        String body = "{\"termsAccepted\":true}";

        var results = runConcurrently(

                        () -> postOfferAcceptance(
                                fixture.applicationReference(),
                                body
                        ),

                        () -> postOfferAcceptance(fixture.applicationReference(), body)
                );

        var firstResponse = results.first();

        var secondResponse = results.second();

        assertThat(firstResponse.statusCode()).isEqualTo(200);

        assertThat(secondResponse.statusCode()).isEqualTo(200);

        assertPolicyApiNoStore(firstResponse);

        assertPolicyApiNoStore(secondResponse);

        var firstJson = jsonMapper.readTree(
                        firstResponse.body()
                );

        var secondJson = jsonMapper.readTree(
                        secondResponse.body()
                );

        assertThat(firstJson.path("status").asString()).isEqualTo("POLICY_ISSUED");

        assertThat(secondJson.path("status").asString()).isEqualTo("POLICY_ISSUED");

        assertThat(firstJson.path("policy").isObject()).isTrue();

        assertThat(secondJson.path("policy").isObject()).isTrue();

        /*
         * Both responses must represent
         * the same issued contractual policy.
         */
        assertThat(secondJson.path("policy")).isEqualTo(firstJson.path("policy"));

        assertThat(secondJson.path("updatedAt")).isEqualTo(firstJson.path("updatedAt"));

        assertThat(firstJson.path("policy").path("policyNumber").asString()).matches("TL-[0-9]{4}-[0-9]{6,19}");

        assertThat(policyCount(fixture.proposalId())).isEqualTo(1L);

        assertThat(eventCount(fixture.proposalId(), "INSURANCE_OFFER_ACCEPTED")).isEqualTo(1L);

        assertThat(eventCount(fixture.proposalId(), "POLICY_ISSUED")).isEqualTo(1L);
    }

    @Test
    void shouldCoordinateConcurrentAcceptanceAndWithdrawal()
            throws Exception {
        var fixture = createAcceptedFixture(
                        "44",
                        Set.of(CoverageExclusion.HAZARDOUS_ACTIVITIES)
                );

        var results = runConcurrently(

                        () -> postOfferAcceptance(
                                fixture.applicationReference(),
                                "{\"termsAccepted\":true}"
                        ),

                        () -> sendPolicyApiRequest(
                                "POST",
                                "/current/withdrawal",
                                fixture.applicationReference(),
                                "{\"reasonCode\":\"APPLY_LATER\"}"
                        )
                );

        var acceptanceResponse = results.first();

        var withdrawalResponse = results.second();

        ProposalStatus finalStatus = ProposalStatus.valueOf(
                        storedStatus(fixture.proposalId())
                );

        assertThat(finalStatus).isIn(ProposalStatus.POLICY_ISSUED, ProposalStatus.WITHDRAWN);

        if (finalStatus
                == ProposalStatus.POLICY_ISSUED) {
            assertOfferOperationResponse(acceptanceResponse, 200, finalStatus);

            assertOfferOperationResponse(withdrawalResponse, 409, finalStatus);

            Policy policy = policyRepository.findByProposalId(
                            fixture.proposalId()
                    ).orElseThrow();

            assertThat(policy.terms() .premiumBreakdown() .loading() .percentage()).isEqualTo(50);

            assertThat(policy.terms().exclusions()).containsExactly(CoverageExclusion.HAZARDOUS_ACTIVITIES);
        } else {
            assertOfferOperationResponse(acceptanceResponse, 409, finalStatus);

            assertOfferOperationResponse(withdrawalResponse, 200, finalStatus);
        }

        assertTerminalOfferState(fixture.proposalId(), finalStatus);
    }

    @Test
    void shouldAllocateUniquePolicyNumbersDuringConcurrentIssuance()
            throws Exception {
        var firstFixture = createAcceptedFixtureForDistinctApplicant(
                        "20",
                        Set.of()
                );

        var secondFixture = createAcceptedFixtureForDistinctApplicant(
                        "20",
                        Set.of()
                );

        var command = new AcceptInsuranceOfferCommand(true);

        var results = runConcurrently(

                        () -> acceptAndLoadPolicy(firstFixture, command),

                        () -> acceptAndLoadPolicy(secondFixture, command)
                );

        Policy first = results.first();

        Policy second = results.second();

        assertThat(first.policyNumber()).isNotEqualTo(second.policyNumber());

        assertThat(first.id()).isNotEqualTo(second.id());

        assertTerminalOfferState(firstFixture.proposalId(), ProposalStatus.POLICY_ISSUED);

        assertTerminalOfferState(secondFixture.proposalId(), ProposalStatus.POLICY_ISSUED);
    }

    @Test
    void shouldAllowConcurrentIdenticalApplicantsAcrossAccounts() throws Exception {
        var command = ProposalTestData.validProposal();
        var other = auth.register("Other Account", "other@example.test", "test-password-123");
        var results = runConcurrently(
                () -> request("POST", "/submissions", null, command, account),
                () -> request("POST", "/submissions", null, command, other));
        assertEquals(201, results.first().statusCode());
        assertEquals(201, results.second().statusCode());
        assertThat(countProposals()).isEqualTo(2);
        assertThat(countStoredReferences()).isEqualTo(2);
        assertThat(countProposalsWithStatus("VALIDATED")).isEqualTo(2);
        assertThat(historyEvents()).containsExactlyInAnyOrder(
                "SUBMITTED", "VALIDATION_PASSED", "SUBMITTED", "VALIDATION_PASSED");
    }

    @Test
    void shouldAllowOnlyOneOpenApplicationForConcurrentDifferentApplicants() throws Exception {
        var first = ProposalTestData.validProposal();
        var second = ((tools.jackson.databind.node.ObjectNode) jsonMapper.valueToTree(first))
                .put("fullName", "Different Applicant")
                .put("email", "applicant2@example.test")
                .put("phoneNumber", "9123456789");

        var results = runConcurrently(
                () -> request("POST", "/drafts", null, first, account),
                () -> request("POST", "/submissions", null, second, account));
        var responses = List.of(results.first(), results.second());

        assertThat(responses.stream().map(HttpResponse::statusCode).toList()).containsExactlyInAnyOrder(201, 409);
        assertThat(parse(responses.stream().filter(response -> response.statusCode() == 409).findFirst().orElseThrow())
                .path("code").asString()).isEqualTo("ACCOUNT_OPEN_PROPOSAL");
        assertThat(countProposals()).isEqualTo(1);
    }

    private ProposalId createValidatedProposal() {
        return createSubmittedFixture().proposalId();
    }

    private String storedStatus(ProposalId proposalId) {
        return jdbcTemplate.queryForObject(
                """
                SELECT status
                FROM proposals
                WHERE id = ?
                """,
                String.class,
                proposalId.value()
        );
    }

    private int storedAttemptCount(ProposalId proposalId) {
        Integer count = jdbcTemplate.queryForObject(
                        """
                        SELECT attempt_count
                        FROM underwriting_cases
                        WHERE proposal_id = ?
                        """,
                        Integer.class,
                        proposalId.value()
                );

        assertThat(count).isNotNull();

        return count;
    }

    private long offerCount(ProposalId proposalId) {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM insurance_offers
                WHERE proposal_id = ?
                """,
                Long.class,
                proposalId.value()
        );

        return count == null ? 0 : count;
    }

    private long attemptHistoryCount(ProposalId proposalId) {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM decision_history
                WHERE proposal_id = ?
                  AND event_type =
                      'UNDERWRITING_ATTEMPT_STARTED'
                """,
                Long.class,
                proposalId.value()
        );

        return count == null ? 0 : count;
    }

    private record SubmittedProposalFixture(

            ProposalId proposalId,

            String applicationReference,
            java.util.UUID ownerId

    ) {
        @Override
        public String toString() {
            return "SubmittedProposalFixture[redacted]";
        }
    }

    private SubmittedProposalFixture createSubmittedFixture() {
        return createSubmittedFixture(ProposalTestData.validProposal(), account);
    }

    /** Fixture creation is sequential; concurrent operations start after setup. */
    private SubmittedProposalFixture createSubmittedFixture(CreateDraftCommand command, AuthService.Session owner) {
        Set<UUID> existingIds = new java.util.HashSet<>(
                jdbcTemplate.queryForList("SELECT id FROM proposals", UUID.class)
        );

        var result = submitProposalService.submitNew(owner.user().id(), command);

        assertThat(result.persisted()).isTrue();
        assertThat(result.status()).isEqualTo(ProposalStatus.VALIDATED);
        assertThat(result.errors()).isEmpty();
        assertThat(result.applicationReference()).isNotBlank();

        List<UUID> newIds = jdbcTemplate.queryForList(
                "SELECT id FROM proposals", UUID.class
        ).stream().filter(id -> !existingIds.contains(id)).toList();

        assertThat(newIds).hasSize(1);

        return new SubmittedProposalFixture(new ProposalId(newIds.getFirst()), result.applicationReference(), owner.user().id());
    }

    private SubmittedProposalFixture createAcceptedFixtureForDistinctApplicant(
            String riskScore,
            Set<CoverageExclusion> exclusions
    ) {
        return finalizeAcceptedFixture(createSubmittedFixtureForDistinctApplicant(), riskScore, exclusions);
    }

    private SubmittedProposalFixture createSubmittedFixtureForDistinctApplicant() {
        long applicantIndex = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM proposals", Long.class
        ) + 1L;

        var original = ProposalTestData.validProposal();
        var command = new CreateDraftCommand(
                "Synthetic Applicant " + applicantIndex,
                "synthetic-" + applicantIndex + "@example.test",
                String.format(Locale.ROOT, "8%09d", applicantIndex),
                original.dateOfBirth(),
                original.gender(),
                original.address(),
                original.occupation(),
                original.occupationCategory(),
                original.annualIncome(),
                original.coverageRequirements(),
                original.healthDeclaration(),
                original.lifestyleDeclaration(),
                original.consentDeclaration(),
                original.seriousMedicalDeclaration()
        );

        var owner = auth.register("Synthetic Co-owner", "owner-" + applicantIndex + "@example.test", "test-password-123");
        return createSubmittedFixture(command, owner);
    }

    private record ComputedAssessment(UnderwritingAttemptContext context, UnderwritingComputationResult computation) {}

    private boolean complete(ComputedAssessment result) {
        return stateService.complete(result.context(), result.computation());
    }

    private MlRiskPrediction aiPrediction(String score) {
        var value = new BigDecimal(score);
        return new MlRiskPrediction(value, value, "rf-v3", "2.0", "PERTURBATION", null,
                List.of(new MlRiskFactor("age", BigDecimal.ONE)), null);
    }

    private ComputedAssessment computeAiResult(

            UnderwritingAttemptContext context,

            String score,

            Set<CoverageExclusion> exclusions

    ) {
        var prediction = aiPrediction(score);

        var validated = predictionValidator.validate(prediction);

        Instant assessedAt = OperationTime.nowAtLeast(
                        context.attemptStartedAt()
                );

        var assessment = decisionPolicy.assess(
                        validated.riskEstimation(),
                        exclusions,
                        assessedAt
                );

        return new ComputedAssessment(

                context,

                UnderwritingComputationResult.aiBased(context, assessment, validated)
        );
    }

    private long eventCount(

            ProposalId proposalId,

            String eventType

    ) {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM decision_history
                WHERE proposal_id = ?
                  AND event_type = ?
                """,
                Long.class,
                proposalId.value(),
                eventType
        );

        assertThat(count).isNotNull();

        return count;
    }

    private record ConcurrentResults<A, B>(A first, B second) {
    }

    private <A, B> ConcurrentResults<A, B> runConcurrently(

            Callable<A> firstOperation,

            Callable<B> secondOperation

    ) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);

        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            Future<A> first = executor.submit(() -> {
                ready.countDown();

                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent operation did not start");
                }

                return firstOperation.call();
            });

            Future<B> second = executor.submit(() -> {
                ready.countDown();

                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent operation did not start");
                }

                return secondOperation.call();
            });

            try {
                assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            } finally {
                start.countDown();
            }

            try {
                return new ConcurrentResults<>(
                        first.get(15, TimeUnit.SECONDS),
                        second.get(15, TimeUnit.SECONDS)
                );
            } finally {
                first.cancel(true);

                second.cancel(true);
            }
        }
    }

    private Policy acceptAndLoadPolicy(
            SubmittedProposalFixture fixture,
            AcceptInsuranceOfferCommand command
    ) {
        var view = acceptInsuranceOfferService.accept(fixture.ownerId(), fixture.applicationReference(), command);
        Policy policy = policyRepository.findByProposalId(fixture.proposalId()).orElseThrow();
        assertThat(view.status()).isEqualTo(ProposalStatus.POLICY_ISSUED);
        assertThat(view.policy().policyNumber()).isEqualTo(policy.policyNumber().value());
        return policy;
    }

    private SubmittedProposalFixture createAcceptedFixture(
            String riskScore,
            Set<CoverageExclusion> exclusions
    ) {
        return finalizeAcceptedFixture(createSubmittedFixture(), riskScore, exclusions);
    }

    private SubmittedProposalFixture finalizeAcceptedFixture(
            SubmittedProposalFixture fixture,
            String riskScore,
            Set<CoverageExclusion> exclusions
    ) {
        var context = stateService.claim(
                        fixture.proposalId()
                ).orElseThrow();

        var computed = computeAiResult(

                        context,

                        riskScore,

                        exclusions
                );

        assertThat(complete(computed)).isTrue();

        return fixture;
    }

    private long policyCount(ProposalId proposalId) {
        Long count = jdbcTemplate.queryForObject(

                        """
                        SELECT COUNT(*)
                        FROM policies
                        WHERE proposal_id = ?
                        """,

                        Long.class,

                        proposalId.value()
                );

        return count == null ? 0L : count;
    }

    private HttpResponse<String> sendPolicyApiRequest(

            String method,

            String path,

            String reference,

            String body

    ) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(

                                URI.create("http://localhost:" + port + "/api/proposals" + path)
                        )

                        .timeout(Duration.ofSeconds(15))

                        .header("Accept", "application/json")
                        .header("Authorization", "Bearer " + account.token());

        if (reference != null) {
            builder.header("X-Application-Reference", reference);
        }

        if (body != null) {
            builder.header("Content-Type", "application/json");
        }

        HttpRequest.BodyPublisher publisher = body == null

                        ? HttpRequest.BodyPublishers.noBody()

                        : HttpRequest.BodyPublishers.ofString(body);

        HttpRequest request = builder.method(method, publisher).build();

        return policyApiHttpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postOfferAcceptance(

            String reference,

            String body

    ) throws Exception {
        return sendPolicyApiRequest("POST", "/current/offer/acceptance", reference, body);
    }

    private void assertPolicyApiNoStore(HttpResponse<String> response) {
        assertThat(

                response.headers().firstValue("Cache-Control").orElse("").toLowerCase(Locale.ROOT)

        ).contains("no-store");
    }

    private void assertTerminalOfferState(ProposalId proposalId, ProposalStatus expectedStatus) {
        assertThat(storedStatus(proposalId)).isEqualTo(expectedStatus.name());

        InsuranceOffer offer = offerRepository.findByProposalId(proposalId).orElseThrow();

        switch (expectedStatus) {
            case POLICY_ISSUED -> {
                assertThat(offer.status()).isEqualTo(InsuranceOfferStatus.ACCEPTED);

                assertThat(offer.respondedAt()).isNotNull();

                assertThat(policyCount(proposalId)).isEqualTo(1L);

                Policy policy = policyRepository.findByProposalId(proposalId).orElseThrow();

                assertThat(policy.offerId()).isEqualTo(offer.id());

                assertThat(policy.proposalId()).isEqualTo(proposalId);

                assertThat(policy.issuedAt()).isEqualTo(offer.respondedAt());
            }

            case OFFER_REJECTED -> {
                assertThat(offer.status()).isEqualTo(InsuranceOfferStatus.REJECTED);

                assertThat(offer.respondedAt()).isNotNull();

                assertThat(policyCount(proposalId)).isZero();

                assertThat(policyRepository.findByProposalId(proposalId)).isEmpty();
            }

            case WITHDRAWN -> {
                assertThat(offer.status()).isEqualTo(InsuranceOfferStatus.WITHDRAWN);

                assertThat(offer.respondedAt()).isNull();

                assertThat(policyCount(proposalId)).isZero();

                assertThat(policyRepository.findByProposalId(proposalId)).isEmpty();
            }

            default -> throw new IllegalArgumentException("Unsupported terminal offer test status");
        }

        /*
         * Exactly one terminal business outcome
         * must be represented in decision history.
         */
        assertThat(
                eventCount(proposalId, "INSURANCE_OFFER_ACCEPTED")
        ).isEqualTo(expectedStatus == ProposalStatus.POLICY_ISSUED ? 1L : 0L);

        assertThat(
                eventCount(proposalId, "POLICY_ISSUED")
        ).isEqualTo(expectedStatus == ProposalStatus.POLICY_ISSUED ? 1L : 0L);

        assertThat(
                eventCount(proposalId, "INSURANCE_OFFER_REJECTED")
        ).isEqualTo(expectedStatus == ProposalStatus.OFFER_REJECTED ? 1L : 0L);

        assertThat(
                eventCount(proposalId, "INSURANCE_OFFER_WITHDRAWN")
        ).isEqualTo(expectedStatus == ProposalStatus.WITHDRAWN ? 1L : 0L);

        assertThat(
                eventCount(proposalId, "WITHDRAWN")
        ).isEqualTo(expectedStatus == ProposalStatus.WITHDRAWN ? 1L : 0L);
    }

    private void assertOfferOperationResponse(
            HttpResponse<String> response,
            int expectedHttpStatus,
            ProposalStatus expectedProposalStatus
    ) {
        assertThat(response.statusCode()).isEqualTo(expectedHttpStatus);

        assertPolicyApiNoStore(response);

        if (expectedHttpStatus == 200) {
            var json = jsonMapper.readTree(
                            response.body()
                    );

            assertThat(json.path("status").asString()).isEqualTo(expectedProposalStatus.name());

            assertThat(json.path("underwriting").isNull()).isTrue();

            if (expectedProposalStatus
                    == ProposalStatus.POLICY_ISSUED) {
                assertThat(json.path("policy").isObject()).isTrue();
            } else {
                assertThat(json.path("policy").isNull()).isTrue();
            }
        }
    }

    private HttpResponse<String> request(
            String method,
            String path,
            String reference,
            Object body,
            AuthService.Session owner
    ) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder().uri(URI.create(
                                "http://localhost:"
                                        + port
                                        + BASE_PATH
                                        + path
                        ))
                        .timeout(Duration.ofSeconds(15))
                        .header("Accept", "application/json")
                        .header("Authorization", "Bearer " + owner.token());

        if (reference != null) {
            builder.header(REFERENCE_HEADER, reference);
        }

        if (body != null) {
            builder.header("Content-Type", "application/json");

            builder.method(method, HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }

        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode parse(HttpResponse<String> response) {
        return jsonMapper.readTree(response.body());
    }

    private long countProposals() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM proposals", Long.class);
    }

    private long countStoredReferences() {
        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM proposals
                WHERE application_reference IS NOT NULL
                """,
                Long.class
        );
    }

    private long countProposalsWithStatus(String status) {
        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM proposals
                WHERE status = ?
                """,
                Long.class,
                status
        );
    }

    private List<String> historyEvents() {
        return jdbcTemplate.queryForList(
                """
                SELECT event_type
                FROM decision_history
                ORDER BY occurred_at, id
                """,
                String.class
        );
    }
}
