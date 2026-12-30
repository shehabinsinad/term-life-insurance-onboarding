package com.insurance.onboarding.integration;


import com.insurance.onboarding.application.offer.AcceptInsuranceOfferCommand;
import com.insurance.onboarding.application.offer.AcceptInsuranceOfferService;
import com.insurance.onboarding.application.offer.RejectInsuranceOfferService;
import com.insurance.onboarding.application.proposal.CreateDraftCommand;
import com.insurance.onboarding.application.proposal.ManageProposalService;
import com.insurance.onboarding.application.view.ProposalViewAssembler;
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
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import com.insurance.onboarding.application.auth.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class OfferAndPolicyIntegrationTest {
    @Autowired
    private AcceptInsuranceOfferService acceptInsuranceOfferService;

    @MockitoSpyBean
    private ProposalViewAssembler proposalViewAssembler;

    @Autowired
    private PolicyRepository policyRepository;

    @Autowired
    private UnderwritingStateService stateService;

    @Autowired
    private SubmitProposalService submitProposalService;

    @Autowired
    private UnderwritingCaseRepository caseRepository;

    @Autowired
    private RejectInsuranceOfferService rejectInsuranceOfferService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private InsuranceOfferRepository offerRepository;

    @Autowired
    private ManageProposalService manageProposalService;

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

    private static final String ISSUANCE_HISTORY_FAILURE = "test_fail_issuance_history";

    @Test
    void shouldWithdrawProposalAndOpenOfferTogether() throws Exception {
        var fixture = createSubmittedFixture();

        ProposalId proposalId = fixture.proposalId();

        var context = stateService.claim(proposalId).orElseThrow();

        var result = computeAiResult(
                        context,
                        "44",
                        Set.of(CoverageExclusion.HIGH_RISK_TRAVEL)
                );

        assertThat(complete(result)).isTrue();

        var originalOffer = offerRepository.findByProposalId(proposalId).orElseThrow();

        assertThat(originalOffer.isOpen()).isTrue();

        var response = sendPolicyApiRequest("POST", "/current/withdrawal", fixture.applicationReference(),
                "{\"reasonCode\":\"PREMIUM_TOO_EXPENSIVE\"}");
        assertThat(response.statusCode()).isEqualTo(200);

        assertThat(storedStatus(proposalId)).isEqualTo("WITHDRAWN");

        var withdrawnOffer = offerRepository.findByProposalId(proposalId).orElseThrow();

        assertThat(withdrawnOffer.status()).isEqualTo(InsuranceOfferStatus.WITHDRAWN);

        assertThat(withdrawnOffer.id()).isEqualTo(originalOffer.id());

        assertThat(withdrawnOffer.terms()).isEqualTo(originalOffer.terms());

        assertThat(caseRepository.findByProposalId(proposalId) .orElseThrow() .isCompleted()).isTrue();

        assertThat(eventCount(proposalId, "INSURANCE_OFFER_WITHDRAWN")).isEqualTo(1);

        assertThat(eventCount(proposalId, "WITHDRAWN")).isEqualTo(1);
        assertThat(withdrawalDetails(proposalId).path("reasonCode").asString()).isEqualTo("PREMIUM_TOO_EXPENSIVE");
    }

    @Test
    void shouldSaveOtherReasonPrivatelyAndReadHistoricalWithdrawal() throws Exception {
        var fixture = createSubmittedFixture();
        var response = sendPolicyApiRequest("POST", "/current/withdrawal", fixture.applicationReference(),
                "{\"reasonCode\":\"OTHER\",\"otherReason\":\"  Special timing  \"}");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).doesNotContain("Special timing", "reasonCode");
        var details = withdrawalDetails(fixture.proposalId());
        assertThat(details.path("reasonCode").asString()).isEqualTo("OTHER");
        assertThat(details.path("otherReason").asString()).isEqualTo("Special timing");

        jdbcTemplate.update("""
                UPDATE decision_history SET details = details - 'reasonCode' - 'otherReason'
                WHERE proposal_id = ? AND event_type = 'WITHDRAWN'
                """, fixture.proposalId().value());
        var resumed = sendPolicyApiRequest("GET", "/current", fixture.applicationReference(), null);
        assertThat(resumed.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(resumed.body()).path("status").asString()).isEqualTo("WITHDRAWN");
        assertThat(resumed.body()).contains("\"eventType\":\"WITHDRAWN\"");
    }

    @Test
    void shouldRejectInvalidAndUnauthorizedWithdrawalWithoutWriting() throws Exception {
        var fixture = createSubmittedFixture();
        var response = sendPolicyApiRequest("POST", "/current/withdrawal", "unknown-reference",
                "{\"reasonCode\":\"APPLY_LATER\"}");
        assertThat(response.statusCode()).isEqualTo(404);
        for (String body : List.of("{}", "{\"reasonCode\":\"UNKNOWN\"}", "{\"reasonCode\":\"OTHER\"}",
                "{\"reasonCode\":\"OTHER\",\"otherReason\":\"  \"}",
                "{\"reasonCode\":\"OTHER\",\"otherReason\":\"" + "a".repeat(201) + "\"}",
                "{\"reasonCode\":\"PREMIUM_TOO_EXPENSIVE\"}")) {
            assertThat(sendPolicyApiRequest("POST", "/current/withdrawal", fixture.applicationReference(), body)
                    .statusCode()).isEqualTo(400);
        }
        assertThat(storedStatus(fixture.proposalId())).isEqualTo("VALIDATED");
        assertThat(eventCount(fixture.proposalId(), "WITHDRAWN")).isZero();
    }

    private JsonNode withdrawalDetails(ProposalId proposalId) {
        return jsonMapper.readTree(jdbcTemplate.queryForObject("""
                SELECT details::text FROM decision_history WHERE proposal_id = ? AND event_type = 'WITHDRAWN'
                """, String.class, proposalId.value()));
    }

    @Test
    void shouldRejectConditionalOfferWithoutChangingTerms() {
        var fixture = createAcceptedFixture(

                        "44",

                        Set.of(CoverageExclusion.HAZARDOUS_ACTIVITIES)
                );

        var originalOffer = offerRepository.findByProposalId(
                        fixture.proposalId()
                ).orElseThrow();

        var originalTerms = originalOffer.terms();

        var result = rejectInsuranceOfferService.reject(
                        account.user().id(), fixture.applicationReference()
                );

        assertThat(result.status()).isEqualTo(ProposalStatus.OFFER_REJECTED);

        var rejectedOffer = offerRepository.findByProposalId(
                        fixture.proposalId()
                ).orElseThrow();

        assertThat(rejectedOffer.status()).isEqualTo(InsuranceOfferStatus.REJECTED);

        assertThat(rejectedOffer.terms()).isEqualTo(originalTerms);

        assertThat(result.underwriting()).isNull();
    }

    @Test
    void shouldReturnSameIssuedPolicyForRepeatedHttpAcceptance()
            throws Exception {
        var fixture = createAcceptedFixture(
                        "20",
                        Set.of()
                );

        String body = "{\"termsAccepted\":true}";

        var first = postOfferAcceptance(
                        fixture.applicationReference(),
                        body
                );

        var second = postOfferAcceptance(
                        fixture.applicationReference(),
                        body
                );

        assertThat(first.statusCode()).isEqualTo(200);

        assertThat(second.statusCode()).isEqualTo(200);

        JsonNode firstJson = jsonMapper.readTree(first.body());

        JsonNode secondJson = jsonMapper.readTree(second.body());

        assertThat(secondJson.path("policy")).isEqualTo(firstJson.path("policy"));

        assertThat(secondJson.path("updatedAt")).isEqualTo(firstJson.path("updatedAt"));

        assertThat(policyCount(fixture.proposalId())).isEqualTo(1L);

        assertThat(eventCount(fixture.proposalId(), "INSURANCE_OFFER_ACCEPTED")).isEqualTo(1);

        assertThat(eventCount(fixture.proposalId(), "POLICY_ISSUED")).isEqualTo(1);

        assertPolicyApiNoStore(first);

        assertPolicyApiNoStore(second);
    }

    @Test
    void shouldRollBackAllIssuanceChangesWhenFinalHistoryFails() {
        var fixture = createAcceptedFixture(
                        "20",
                        Set.of()
                );

        withIssuanceHistoryFailure(() ->
                assertThatThrownBy(() -> acceptInsuranceOfferService.accept(
                        account.user().id(), fixture.applicationReference(), new AcceptInsuranceOfferCommand(true)
                )).isInstanceOf(RuntimeException.class)
                        .satisfies(this::assertInjectedIssuanceHistoryFailure)
        );

        assertIssuanceRolledBack(fixture.proposalId(), ProposalStatus.ACCEPTED);
    }

    @Test
    void shouldRollBackIssuanceWhenApplicantResponseAssemblyFails() {
        var fixture = createAcceptedFixture(
                        "20",
                        Set.of()
                );

        var failure = new IllegalStateException("Controlled response assembly failure");
        // Configure the spy without invoking the MANDATORY transaction interceptor.
        ProposalViewAssembler assemblerTarget = AopTestUtils.getUltimateTargetObject(proposalViewAssembler);
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            assertThat(policyCount(fixture.proposalId())).isEqualTo(1);
            throw failure;
        }).when(assemblerTarget).assemble(any());

        assertThatThrownBy(() -> acceptInsuranceOfferService.accept(
                account.user().id(), fixture.applicationReference(),
                new AcceptInsuranceOfferCommand(true)
        )).isSameAs(failure);

        assertIssuanceRolledBack(fixture.proposalId(), ProposalStatus.ACCEPTED);
    }

    @Test
    void shouldPreserveIssuedContractualSnapshotsDuringResumption() {
        var fixture = createAcceptedFixture(
                        "44",
                        Set.of(CoverageExclusion.HAZARDOUS_ACTIVITIES)
                );

        InsuranceOffer originalOffer = offerRepository.findByProposalId(
                        fixture.proposalId()
                ).orElseThrow();

        Policy issued = acceptAndLoadPolicy(
                        fixture,

                        new AcceptInsuranceOfferCommand(true)
                );

        var originalSnapshots = jdbcTemplate.queryForMap(

                        """
                        SELECT to_jsonb(p)::text AS persisted_snapshot
                        FROM policies p
                        WHERE p.id = ?
                        """,

                        issued.id().value()
                );

        for (int i = 0; i < 3; i++) {
            var view = manageProposalService.resume(
                            account.user().id(), fixture.applicationReference()
                    );

            assertThat(view.status()).isEqualTo(ProposalStatus.POLICY_ISSUED);

            assertThat(view.policy().policyNumber()).isEqualTo(
                            issued.policyNumber().value()
                    );
        }

        Policy restored = policyRepository.findById(
                        issued.id()
                ).orElseThrow();

        assertThat(restored.terms().premiumBreakdown())

                .usingRecursiveComparison()

                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)

                .isEqualTo(originalOffer.terms() .premiumBreakdown());

        assertThat(restored.terms().exclusions()).isEqualTo(
                        originalOffer.terms().exclusions()
                );

        assertThat(restored.policyholderDetails()).usingRecursiveComparison()
                .isEqualTo(issued.policyholderDetails());

        var restoredSnapshots = jdbcTemplate.queryForMap(

                        """
                        SELECT to_jsonb(p)::text AS persisted_snapshot
                        FROM policies p
                        WHERE p.id = ?
                        """,

                        issued.id().value()
                );

        assertThat(restoredSnapshots).isEqualTo(originalSnapshots);

        assertTerminalOfferState(fixture.proposalId(), ProposalStatus.POLICY_ISSUED);
    }

    @Test
    void shouldListOnlyIssuedPoliciesForTheSignedInOwnerInIssueOrder() throws Exception {
        var first = createAcceptedFixture("20", Set.of());
        var empty = getPolicies("", account);
        assertThat(empty.statusCode()).isEqualTo(200);
        assertThat(empty.body()).isEqualTo("[]");
        assertPolicyApiNoStore(empty);

        Policy older = acceptAndLoadPolicy(first, new AcceptInsuranceOfferCommand(true));
        JsonNode one = jsonMapper.readTree(getPolicies("", account).body());
        assertThat(one.size()).isEqualTo(1);
        var card = one.get(0);
        assertThat(card.size()).isEqualTo(6);
        assertThat(card.path("policyNumber").asString()).isEqualTo(older.policyNumber().value());
        assertThat(card.path("sumAssured").asDecimal()).isEqualByComparingTo(
                older.terms().pricingInput().sumAssured().value().amount());
        assertThat(card.path("policyTerm").asInt()).isEqualTo(older.period().policyTerm());
        assertThat(card.path("commencementDate").asString()).isEqualTo(older.period().commencementDate().toString());
        assertThat(card.path("annualPremium").asDecimal()).isEqualByComparingTo(
                older.terms().premiumBreakdown().annualPremium().amount());
        assertThat(card.path("paymentFrequency").asString())
                .isEqualTo(older.terms().pricingInput().paymentFrequency().name());

        Policy newer = acceptAndLoadPolicy(createAcceptedFixture("44", Set.of(CoverageExclusion.HIGH_RISK_TRAVEL)),
                new AcceptInsuranceOfferCommand(true));
        createSubmittedFixture();
        var owner = account;
        account = auth.register("Other Owner", "other@example.test", "test-password-123");
        Policy separate = acceptAndLoadPolicy(createAcceptedFixture("20", Set.of()), new AcceptInsuranceOfferCommand(true));

        JsonNode mine = jsonMapper.readTree(getPolicies("", owner).body());
        assertThat(mine.size()).isEqualTo(2);
        assertThat(mine.get(0).path("policyNumber").asString()).isEqualTo(newer.policyNumber().value());
        assertThat(mine.get(1)).isEqualTo(card);
        JsonNode theirs = jsonMapper.readTree(getPolicies("", account).body());
        assertThat(theirs.size()).isEqualTo(1);
        assertThat(theirs.get(0).path("policyNumber").asString()).isEqualTo(separate.policyNumber().value());
    }

    @Test
    void shouldProtectPolicyReadsAndReturnOnlyTheIssuedContract() throws Exception {
        var fixture = createAcceptedFixture("44", Set.of(CoverageExclusion.HAZARDOUS_ACTIVITIES));
        var accepted = postOfferAcceptance(fixture.applicationReference(), "{\"termsAccepted\":true}");
        assertThat(accepted.statusCode()).isEqualTo(200);
        JsonNode snapshot = jsonMapper.readTree(accepted.body()).path("policy");
        String path = "/" + snapshot.path("policyNumber").asString();
        assertThat(getPolicies("", null).statusCode()).isEqualTo(401);
        assertThat(getPolicies(path, null).statusCode()).isEqualTo(401);

        var other = auth.register("Other Owner", "other@example.test", "test-password-123");
        var forbidden = getPolicies(path, other);
        assertThat(forbidden.statusCode()).isEqualTo(404);
        assertPolicyApiNoStore(forbidden);
        for (String unavailable : List.of("/TL-2026-999999999999999999", "/invalid", "/TL-2026-000000")) {
            var missing = getPolicies(unavailable, account);
            assertThat(missing.statusCode()).isEqualTo(404);
            assertThat(missing.body()).isEqualTo(forbidden.body());
        }
        var stored = policyRepository.findByProposalId(fixture.proposalId()).orElseThrow();
        var response = getPolicies(path, account);
        assertThat(response.statusCode()).isEqualTo(200);
        assertPolicyApiNoStore(response);
        JsonNode details = jsonMapper.readTree(response.body());
        assertThat(details.size()).isEqualTo(2);
        assertThat(details.path("policyholderName").asString()).isEqualTo(stored.policyholderDetails().fullName());
        assertThat(details.path("policy")).isEqualTo(snapshot);
        assertThat(snapshot.path("exclusions").get(0).path("code").asString()).isEqualTo("HAZARDOUS_ACTIVITIES");
        JsonNode schedule = snapshot.path("premium").path("paymentSchedule");
        var frozen = stored.terms().premiumBreakdown().paymentSchedule();
        assertThat(schedule.path("regularInstallment").asDecimal()).isEqualByComparingTo(frozen.regularInstallment().amount());
        assertThat(schedule.path("finalInstallment").asDecimal()).isEqualByComparingTo(frozen.finalInstallment().amount());
        assertThat(policyCount(fixture.proposalId())).isEqualTo(1);
        assertThat(eventCount(fixture.proposalId(), "POLICY_ISSUED")).isEqualTo(1);
    }

    private HttpResponse<String> getPolicies(String suffix, AuthService.Session caller) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/policies" + suffix))
                .timeout(Duration.ofSeconds(15)).GET();
        if (caller != null) {
            request.header("Authorization", "Bearer " + caller.token());
        }
        return policyApiHttpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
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

    private record SubmittedProposalFixture(

            ProposalId proposalId,

            String applicationReference

    ) {
        @Override
        public String toString() {
            return "SubmittedProposalFixture[redacted]";
        }
    }

    private SubmittedProposalFixture createSubmittedFixture() {
        return createSubmittedFixture(ProposalTestData.validProposal());
    }

    /** Fixture creation is sequential; concurrent operations start after setup. */
    private SubmittedProposalFixture createSubmittedFixture(CreateDraftCommand command) {
        Set<UUID> existingIds = new java.util.HashSet<>(
                jdbcTemplate.queryForList("SELECT id FROM proposals", UUID.class)
        );

        var result = submitProposalService.submitNew(account.user().id(), command);

        assertThat(result.persisted()).isTrue();
        assertThat(result.status()).isEqualTo(ProposalStatus.VALIDATED);
        assertThat(result.errors()).isEmpty();
        assertThat(result.applicationReference()).isNotBlank();

        List<UUID> newIds = jdbcTemplate.queryForList(
                "SELECT id FROM proposals", UUID.class
        ).stream().filter(id -> !existingIds.contains(id)).toList();

        assertThat(newIds).hasSize(1);

        return new SubmittedProposalFixture(new ProposalId(newIds.getFirst()), result.applicationReference());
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

    private Policy acceptAndLoadPolicy(
            SubmittedProposalFixture fixture,
            AcceptInsuranceOfferCommand command
    ) {
        var view = acceptInsuranceOfferService.accept(account.user().id(), fixture.applicationReference(), command);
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

    /**
     * Failure injection must never modify a database
     * outside the dedicated integration test environment.
     */
    private void requirePolicyFailureInjectionTestDatabase() {
        String databaseName = jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                );

        if (!"term_life_onboarding_test".equals(databaseName)) {
            throw new IllegalStateException(
                    "Policy failure injection requires "
                            + "the dedicated test database"
            );
        }
    }

    /**
     * Executes a test operation while a controlled
     * database failure constraint is installed.
     *
     * The constraint is removed even when the
     * tested operation or an assertion fails.
     */
    private void withIssuanceHistoryFailure(Runnable operation) {
        requirePolicyFailureInjectionTestDatabase();
        jdbcTemplate.execute("""
                ALTER TABLE decision_history
                ADD CONSTRAINT test_fail_issuance_history
                CHECK (event_type <> 'POLICY_ISSUED') NOT VALID
                """);

        try {
            operation.run();
        } finally {
            jdbcTemplate.execute("""
                    ALTER TABLE decision_history
                    DROP CONSTRAINT IF EXISTS test_fail_issuance_history
                    """);
        }
    }

    private void assertIssuanceRolledBack(ProposalId proposalId, ProposalStatus originalStatus) {
        assertThat(storedStatus(proposalId)).isEqualTo(originalStatus.name());

        var offer = offerRepository.findByProposalId(proposalId).orElseThrow();

        assertThat(offer.status()).isEqualTo(InsuranceOfferStatus.OPEN);

        assertThat(offer.respondedAt()).isNull();

        assertThat(policyCount(proposalId)).isZero();

        assertThat(policyRepository.findByProposalId(proposalId)).isEmpty();

        assertThat(eventCount(proposalId, "INSURANCE_OFFER_ACCEPTED")).isZero();

        assertThat(eventCount(proposalId, "POLICY_ISSUED")).isZero();

        /*
         * Earlier committed business events
         * must not be removed by issuance rollback.
         */
        assertThat(eventCount(proposalId, "INSURANCE_OFFER_CREATED")).isEqualTo(1L);

        assertThat(eventCount(proposalId, "UNDERWRITING_ASSESSMENT_COMPLETED")).isEqualTo(1L);
    }

    private void assertInjectedIssuanceHistoryFailure(Throwable failure) {
        Throwable cause = failure;

        boolean expectedConstraintFound = false;

        while (cause != null) {
            if (cause instanceof SQLException sqlException) {
                String message = sqlException.getMessage();

                if (
                        "23514".equals(sqlException.getSQLState())

                                && message != null

                                && message.contains(
                                ISSUANCE_HISTORY_FAILURE
                        )
                ) {
                    expectedConstraintFound = true;

                    break;
                }
            }

            cause = cause.getCause();
        }

        assertThat(expectedConstraintFound)

                .as(
                        "Expected PostgreSQL check constraint "
                                + "violation: %s",
                        ISSUANCE_HISTORY_FAILURE
                )

                .isTrue();
    }
}
