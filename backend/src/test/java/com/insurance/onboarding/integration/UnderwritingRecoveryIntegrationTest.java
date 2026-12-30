package com.insurance.onboarding.integration;

import com.insurance.onboarding.application.proposal.CreateDraftCommand;
import com.insurance.onboarding.application.proposal.ManageProposalService;
import com.insurance.onboarding.application.proposal.WithdrawProposalCommand;
import com.insurance.onboarding.application.proposal.SubmitProposalService;
import com.insurance.onboarding.application.shared.OperationTime;
import com.insurance.onboarding.application.underwriting.*;
import com.insurance.onboarding.domain.offer.*;
import com.insurance.onboarding.domain.proposal.*;
import com.insurance.onboarding.domain.underwriting.CoverageExclusion;
import com.insurance.onboarding.domain.underwriting.UnderwritingCaseRepository;
import com.insurance.onboarding.domain.underwriting.UnderwritingDecisionPolicy;
import com.insurance.onboarding.domain.underwriting.UnderwritingFailureReason;
import com.insurance.onboarding.infrastructure.underwriting.UnderwritingRecoveryProperties;
import com.insurance.onboarding.infrastructure.underwriting.ProposalValidatedEventListener;
import com.insurance.onboarding.infrastructure.underwriting.UnderwritingRecoveryScheduler;
import com.insurance.onboarding.integration.support.ProposalTestData;
import com.insurance.onboarding.integration.support.TestDatabaseCleaner;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import com.insurance.onboarding.application.auth.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class UnderwritingRecoveryIntegrationTest {
    @Autowired
    private ProposalRepository proposalRepository;

    @Autowired
    private UnderwritingProcessingService processingService;

    @MockitoBean
    private RiskEstimationGateway riskGateway;

    @Autowired
    private UnderwritingStateService stateService;

    @Autowired
    private UnderwritingRecoveryQuery recoveryQuery;

    @Autowired
    private SubmitProposalService submitProposalService;

    @Autowired
    private SubmissionAssessmentDateResolver dateResolver;

    @Autowired
    private UnderwritingCaseRepository caseRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private ManageProposalService manageProposalService;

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

    private static final Instant RECOVERY_TEST_TIME = Instant.parse("2030-01-01T10:00:00Z");

    @Test
    void shouldIgnoreAssessmentAfterApplicantWithdraws() {
        var fixture = createSubmittedFixture();

        ProposalId proposalId = fixture.proposalId();

        var context = stateService.claim(proposalId).orElseThrow();

        var result = computeAiResult(
                        context,
                        "20",
                        Set.of()
                );

        manageProposalService.withdraw(account.user().id(), fixture.applicationReference(), new WithdrawProposalCommand("APPLY_LATER", null));

        assertThat(storedStatus(proposalId)).isEqualTo("WITHDRAWN");

        assertThat(complete(result)).isFalse();

        assertThat(storedStatus(proposalId)).isEqualTo("WITHDRAWN");

        assertThat(offerCount(proposalId)).isZero();

        assertThat(eventCount(proposalId, "WITHDRAWN")).isEqualTo(1);

        assertThat(eventCount(proposalId, "UNDERWRITING_ASSESSMENT_COMPLETED")).isZero();
    }

    @Test
    void shouldRepairLegacyExhaustedCaseToPending() {
        ProposalId proposalId = createValidatedProposal();

        /*
         * Deliberately construct the legacy intermediate
         * state using the older domain failure helper.
         */
        for (int attempt = 1; attempt <= 3; attempt++) {
            startLegacyAttempt(proposalId);

            recordFailedAttempt(proposalId);
        }

        assertThat(storedStatus(proposalId)).isEqualTo("UNDER_UNDERWRITING");

        var underwritingCase = caseRepository.findByProposalId(proposalId).orElseThrow();

        assertThat(underwritingCase.hasExhaustedAttempts()).isTrue();

        long existingFailureEvents = eventCount(proposalId, "UNDERWRITING_ATTEMPT_FAILED");

        var outcome = recoverAt(

                        proposalId,

                        underwritingCase.getUpdatedAt().plusSeconds(120)
                );

        assertThat(outcome).isFalse();

        assertThat(storedStatus(proposalId)).isEqualTo("PENDING");

        assertThat(storedAttemptCount(proposalId)).isEqualTo(3);

        assertThat(offerCount(proposalId)).isZero();

        assertThat(eventCount(proposalId, "UNDERWRITING_ATTEMPT_FAILED")).isEqualTo(existingFailureEvents);

        assertThat(eventCount(proposalId, "UNDERWRITING_PENDING")).isEqualTo(1);

        var reason = jdbcTemplate.queryForObject(

                        """
                        SELECT details ->> 'reason'
                        FROM decision_history
                        WHERE proposal_id = ?
                          AND event_type = 'UNDERWRITING_PENDING'
                        """,

                        String.class,

                        proposalId.value()
                );

        assertThat(reason).isEqualTo("RECOVERY_EXHAUSTED_ATTEMPTS");
    }

    @Test
    void shouldRepairAbandonedWorkAndRedispatchOnlyUnclaimedWork() {
        var abandoned = createValidatedProposal();
        var attempt = stateService.claim(abandoned).orElseThrow();
        var lateResult = computeAiResult(attempt, "20", Set.of());
        var unclaimed = createSubmittedFixtureForDistinctApplicant().proposalId();
        setProposalRecoveryTimestamp(unclaimed, attempt.attemptStartedAt().minusSeconds(10));
        when(riskGateway.estimate(any())).thenAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            assertThat(storedStatus(abandoned)).isEqualTo("PENDING");
            assertThat(storedStatus(unclaimed)).isEqualTo("UNDER_UNDERWRITING");
            return aiPrediction("20");
        });
        var dispatcher = new ProposalValidatedEventListener(Runnable::run, processingService);
        var properties = new UnderwritingRecoveryProperties(
                true, Duration.ofSeconds(60), Duration.ofSeconds(30), Duration.ofSeconds(30), 1);
        var scheduler = new UnderwritingRecoveryScheduler(recoveryQuery, stateService, Optional.of(dispatcher),
                properties, Clock.fixed(attempt.attemptStartedAt().plusSeconds(120), ZoneOffset.UTC));

        scheduler.recover();

        assertThat(storedStatus(abandoned)).isEqualTo("PENDING");
        assertThat(storedAttemptCount(abandoned)).isEqualTo(1);
        assertThat(offerCount(abandoned)).isZero();
        assertThat(eventCount(abandoned, "UNDERWRITING_ATTEMPT_FAILED")).isEqualTo(1);
        assertThat(eventCount(abandoned, "UNDERWRITING_PENDING")).isEqualTo(1);
        assertThat(storedStatus(unclaimed)).isEqualTo("VALIDATED");
        assertThat(complete(lateResult)).isFalse();
        assertThat(stateService.fail(attempt, UnderwritingFailureReason.TIMEOUT)).isFalse();
        assertThat(eventCount(abandoned, "UNDERWRITING_ASSESSMENT_COMPLETED")).isZero();
        verifyNoInteractions(riskGateway);

        scheduler.recover();

        assertThat(storedStatus(unclaimed)).isEqualTo("ACCEPTED");
        assertThat(storedAttemptCount(unclaimed)).isEqualTo(1);
        assertThat(offerCount(unclaimed)).isEqualTo(1);
        verify(riskGateway).estimate(any());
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

    private UnderwritingAttemptContext startLegacyAttempt(ProposalId proposalId) {
        if ("VALIDATED".equals(storedStatus(proposalId))) {
            return stateService.claim(proposalId).orElseThrow();
        }
        return new TransactionTemplate(transactionManager).execute(status -> {
            var proposal = proposalRepository.findByIdForUpdate(proposalId).orElseThrow();
            var underwritingCase = caseRepository.findByProposalId(proposalId).orElseThrow();
            var now = OperationTime.nowAtLeast(underwritingCase.getUpdatedAt());
            underwritingCase.startAttempt(now);
            var saved = caseRepository.save(underwritingCase);
            return new UnderwritingAttemptContext(proposalId, saved.getAttemptCount(),
                    proposal.getDetails(), dateResolver.resolve(proposalId), saved.getAttemptStartedAt());
        });
    }

    private void recordFailedAttempt(ProposalId proposalId) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);

        template.executeWithoutResult(status -> {
            var underwritingCase = caseRepository.findByProposalId(proposalId).orElseThrow();

            boolean recorded = underwritingCase.failAttempt(
                            underwritingCase.getAttemptCount(),
                            UnderwritingFailureReason.SERVICE_UNAVAILABLE,
                            OperationTime.nowAtLeast(underwritingCase.getUpdatedAt())
                    );

            assertThat(recorded).isTrue();

            caseRepository.save(underwritingCase);
        });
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
        return createSubmittedFixture(ProposalTestData.validProposal(), account.user().id());
    }

    /** Fixture creation is sequential; concurrent operations start after setup. */
    private SubmittedProposalFixture createSubmittedFixture(CreateDraftCommand command, UUID ownerId) {
        Set<UUID> existingIds = new java.util.HashSet<>(
                jdbcTemplate.queryForList("SELECT id FROM proposals", UUID.class)
        );

        var result = submitProposalService.submitNew(ownerId, command);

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

        var other = auth.register("Other Synthetic Account", "recovery-owner@example.test", "test-password-123");
        return createSubmittedFixture(command, other.user().id());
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

    private void setProposalRecoveryTimestamp(

            ProposalId proposalId,

            Instant updatedAt

    ) {
        jdbcTemplate.update(

                """
                UPDATE proposals

                SET created_at = LEAST(created_at, ?),
                    updated_at = ?

                WHERE id = ?
                """,

                Timestamp.from(updatedAt),

                Timestamp.from(updatedAt),

                proposalId.value()
        );
    }

    private boolean recoverAt(

            ProposalId proposalId,

            Instant referenceTime

    ) {
        return stateService.recover(proposalId, referenceTime.minusSeconds(60), referenceTime.minusSeconds(30));
    }
}
