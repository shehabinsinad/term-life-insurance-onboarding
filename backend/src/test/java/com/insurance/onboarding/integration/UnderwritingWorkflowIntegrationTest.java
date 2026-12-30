package com.insurance.onboarding.integration;

import com.insurance.onboarding.application.underwriting.UnderwritingProcessingService;
import com.insurance.onboarding.domain.proposal.ProposalId;
import com.insurance.onboarding.domain.proposal.ProposalStatus;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import java.util.ArrayList;

import com.insurance.onboarding.application.proposal.CreateDraftCommand;
import com.insurance.onboarding.application.proposal.ManageProposalService;
import com.insurance.onboarding.application.proposal.SubmitProposalService;
import com.insurance.onboarding.application.shared.OperationTime;
import com.insurance.onboarding.application.underwriting.*;
import com.insurance.onboarding.application.view.ApplicantUnderwritingOutcome;
import com.insurance.onboarding.domain.offer.*;
import com.insurance.onboarding.domain.proposal.*;
import com.insurance.onboarding.domain.underwriting.AssessmentSource;
import com.insurance.onboarding.domain.underwriting.CoverageExclusion;
import com.insurance.onboarding.domain.underwriting.MedicalReferralReason;
import com.insurance.onboarding.domain.underwriting.UnderwritingCaseRepository;
import com.insurance.onboarding.domain.underwriting.UnderwritingDecisionPolicy;
import com.insurance.onboarding.domain.underwriting.UnderwritingFailureReason;
import com.insurance.onboarding.infrastructure.underwriting.ProposalValidatedEventListener;
import com.insurance.onboarding.integration.support.ProposalTestData;
import com.insurance.onboarding.integration.support.TestDatabaseCleaner;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import com.insurance.onboarding.application.auth.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(UnderwritingWorkflowIntegrationTest.EventTestConfiguration.class)
class UnderwritingWorkflowIntegrationTest {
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
    private InsuranceOfferRepository offerRepository;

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
        capturingExecutor.tasks.clear();
        capturingExecutor.reject = false;
        reset(testWorkerHolder.worker);

        TestDatabaseCleaner.clean(dataSource, jdbcTemplate);
        account = auth.register("Synthetic Account", "owner@example.test", "test-password-123");
    }

    private final MlPredictionValidator predictionValidator = new MlPredictionValidator("rf-v3");

    private final UnderwritingDecisionPolicy decisionPolicy = new UnderwritingDecisionPolicy();

    @Autowired
    private CapturingExecutor capturingExecutor;

    @Autowired
    private TestWorkerHolder testWorkerHolder;

    static class CapturingExecutor {
        final List<Runnable> tasks = new ArrayList<>();

        boolean reject;

        void execute(Runnable task) {
            if (reject) {
                throw new java.util.concurrent.RejectedExecutionException("Controlled queue rejection");
            }

            tasks.add(task);
        }
    }

    static class TestWorkerHolder {
        final UnderwritingProcessingService worker = mock(UnderwritingProcessingService.class);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class EventTestConfiguration {
        @Bean
        CapturingExecutor capturingExecutor() {
            return new CapturingExecutor();
        }

        @Bean
        TestWorkerHolder testWorkerHolder() {
            return new TestWorkerHolder();
        }

        @Bean
        ProposalValidatedEventListener testEventListener(

                CapturingExecutor executor,

                TestWorkerHolder holder

        ) {
            return new ProposalValidatedEventListener(executor::execute, holder.worker);
        }
    }

    @Test
    void shouldPreserveOriginalSubmissionAssessmentDate() {
        ProposalId proposalId = createValidatedProposal();

        /*
         * Simulate historical assessment evidence.
         * Do not use the current date as a fallback.
         */
        jdbcTemplate.update(
                """
                UPDATE decision_history
                SET details = jsonb_set(
                    details,
                    '{assessmentDate}',
                    '"2026-11-30"'::jsonb
                )
                WHERE proposal_id = ?
                  AND event_type = 'VALIDATION_PASSED'
                """,
                proposalId.value()
        );

        LocalDate expected = LocalDate.of(2026, 11, 30);

        assertThat(dateResolver.resolve(proposalId)).isEqualTo(expected);

        UnderwritingAttemptContext context = stateService.claim(proposalId).orElseThrow();

        assertThat(context.assessmentDate()).isEqualTo(expected);
    }

    @Test
    void shouldCommitClaimBeforeComputingAndRecordTechnicalFailure() {
        var proposalId = createValidatedProposal();
        when(riskGateway.estimate(any())).thenAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            assertThat(storedStatus(proposalId)).isEqualTo("UNDER_UNDERWRITING");
            assertThat(storedAttemptCount(proposalId)).isEqualTo(1);
            assertThat(attemptHistoryCount(proposalId)).isEqualTo(1);
            throw new MlRiskEstimationException(UnderwritingFailureReason.SERVICE_UNAVAILABLE);
        });
        processingService.process(proposalId);
        processingService.process(proposalId);

        verify(riskGateway).estimate(any());
        assertThat(storedStatus(proposalId)).isEqualTo("PENDING");
        assertThat(storedAttemptCount(proposalId)).isEqualTo(1);
        assertThat(offerCount(proposalId)).isZero();
        assertThat(eventCount(proposalId, "UNDERWRITING_PENDING")).isEqualTo(1);
        assertThat(eventCount(proposalId, "UNDERWRITING_ASSESSMENT_COMPLETED")).isZero();
        assertThat(caseRepository.findByProposalId(proposalId).orElseThrow().getLastFailure().reason())
                .isEqualTo(UnderwritingFailureReason.SERVICE_UNAVAILABLE);
    }

    @Test
    void shouldAtomicallyFinalizeAcceptanceWithTerms() {
        ProposalId proposalId = createValidatedProposal();

        var context = stateService.claim(proposalId).orElseThrow();

        var result = computeAiResult(
                        context,
                        "44.44099581508334",
                        Set.of(CoverageExclusion.HAZARDOUS_ACTIVITIES)
                );

        assertThat(complete(result)).isTrue();

        assertThat(storedStatus(proposalId)).isEqualTo("ACCEPTED_WITH_TERMS");

        var offer = offerRepository.findByProposalId(proposalId).orElseThrow();

        assertThat(offer.status()).isEqualTo(InsuranceOfferStatus.OPEN);

        assertThat(offer.terms().hasSpecialTerms()).isTrue();

        assertThat(offer.terms().exclusions()).containsExactly(CoverageExclusion.HAZARDOUS_ACTIVITIES);

        var premium = offer.terms().premiumBreakdown();

        assertThat(premium.loading().percentage()).isEqualTo(50);

        assertThat(premium.loadingAmount().amount()).isPositive();

        assertThat(premium.annualPremium().amount()).isEqualByComparingTo(
                        premium.standardAnnualPremium().amount().add(premium.loadingAmount() .amount())
                );

        assertThat(offerCount(proposalId)).isEqualTo(1);

        var evidence = jdbcTemplate.queryForMap("""
                SELECT details ->> 'source' AS source,
                       details ->> 'normalizedRiskScore' AS score,
                       details ->> 'modelVersion' AS model,
                       details ->> 'featureSchemaVersion' AS schema_version,
                       details ->> 'explanationMethod' AS explanation
                FROM decision_history
                WHERE proposal_id = ? AND event_type = 'UNDERWRITING_ASSESSMENT_COMPLETED'
                """, proposalId.value());
        assertThat(evidence)
                .containsEntry("source", "AI")
                .containsEntry("score", "44")
                .containsEntry("model", "rf-v3")
                .containsEntry("schema_version", "2.0")
                .containsEntry("explanation", "PERTURBATION");

        assertThat(eventCount(proposalId, "INSURANCE_OFFER_CREATED")).isEqualTo(1);
    }

    @Test
    void shouldFinalizeMandatoryReferralWithoutCreatingOffer() {
        var proposal = createSubmittedFixture(ProposalTestData.terminalIllnessProposal());

        processingService.process(proposal.proposalId());

        verifyNoInteractions(riskGateway);
        assertThat(storedStatus(proposal.proposalId())).isEqualTo("REFERRED_TO_UNDERWRITER");
        assertThat(offerCount(proposal.proposalId())).isZero();
        var assessed = caseRepository.findByProposalId(proposal.proposalId()).orElseThrow();
        assertThat(assessed.isCompleted()).isTrue();
        assertThat(assessed.getAssessment().source()).isEqualTo(AssessmentSource.RULE);
        assertThat(assessed.getAssessment().riskScore()).isNull();
        assertThat(assessed.getAssessment().referralReasons()).containsExactly(MedicalReferralReason.TERMINAL_ILLNESS);
        assertThat(eventCount(proposal.proposalId(), "UNDERWRITING_ASSESSMENT_COMPLETED")).isEqualTo(1);
        var view = manageProposalService.resume(account.user().id(), proposal.applicationReference());
        assertThat(view.underwriting().outcome()).isEqualTo(ApplicantUnderwritingOutcome.REFERRED_TO_UNDERWRITER);
        assertThat(view.underwriting().riskBand()).isNull();
    }

    @Test
    void shouldRollbackFinalizationWhenOfferHistoryFails() {
        ProposalId proposalId = createValidatedProposal();

        var context = stateService.claim(proposalId).orElseThrow();

        var result = computeAiResult(
                        context,
                        "44",
                        Set.of()
                );

        jdbcTemplate.execute(
                """
                ALTER TABLE decision_history
                ADD CONSTRAINT test_reject_offer_history
                CHECK (event_type <> 'INSURANCE_OFFER_CREATED')
                """
        );

        try {
            assertThatThrownBy(
                    () -> complete(result)
            ).isInstanceOf(DataIntegrityViolationException.class).hasStackTraceContaining(
                    "test_reject_offer_history"
            );

            assertFinalizationNotCommitted(proposalId);
        } finally {
            jdbcTemplate.execute(
                    """
                    ALTER TABLE decision_history
                    DROP CONSTRAINT IF EXISTS
                        test_reject_offer_history
                    """
            );
        }

        /*
         * The same result should still be finalizable
         * after the temporary persistence problem is removed.
         */
        assertThat(complete(result)).isTrue();

        assertThat(storedStatus(proposalId)).isEqualTo("ACCEPTED_WITH_TERMS");

        assertThat(offerCount(proposalId)).isEqualTo(1);
    }

    @Test
    void shouldNotExposeInternalEvidenceForAiReferral() {
        var fixture = createSubmittedFixture();

        var context = stateService.claim(
                        fixture.proposalId()
                ).orElseThrow();

        var computed = computeAiResult(

                        context,

                        "92",

                        Set.of()
                );

        assertThat(complete(computed)).isTrue();

        var view = manageProposalService.resume(account.user().id(), fixture.applicationReference());

        assertThat(view.status()).isEqualTo(ProposalStatus.REFERRED_TO_UNDERWRITER);

        var underwriting = view.underwriting();

        assertThat(underwriting.outcome()).isEqualTo(
                        ApplicantUnderwritingOutcome.REFERRED_TO_UNDERWRITER
                );

        assertThat(underwriting.riskBand()).isNull();

        assertThat(underwriting.riskFactors()).isEmpty();

        assertThat(underwriting.offer()).isNull();

        /*
         * Privacy filtering must not delete the
         * original internal assessment.
         */
        assertThat(
                caseRepository.findByProposalId(
                        fixture.proposalId()
                ).orElseThrow().isCompleted()
        ).isTrue();
    }

    @Test
    void shouldDispatchUnderwritingAfterValidNewSubmission() {
        var result = submitProposalService.submitNew(account.user().id(), ProposalTestData.validProposal());

        assertThat(result.persisted()).isTrue();

        assertThat(result.status()).isEqualTo(ProposalStatus.VALIDATED);

        assertThat(capturingExecutor.tasks).hasSize(1);

        verifyNoInteractions(testWorkerHolder.worker);

        UUID storedId = jdbcTemplate.queryForObject("SELECT id FROM proposals", UUID.class);

        ProposalId proposalId = new ProposalId(storedId);

        capturingExecutor.tasks.getFirst().run();

        verify(testWorkerHolder.worker).process(proposalId);
    }

    @Test
    void shouldNotDispatchUnderwritingWhenSubmissionRollsBack() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);

        template.executeWithoutResult(status -> {
            var result = submitProposalService.submitNew(account.user().id(), ProposalTestData.validProposal());

            assertThat(result.persisted()).isTrue();

            assertThat(capturingExecutor.tasks).isEmpty();

            status.setRollbackOnly();
        });

        assertThat(capturingExecutor.tasks).isEmpty();

        verifyNoInteractions(testWorkerHolder.worker);

        Long proposalCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM proposals", Long.class);

        assertThat(proposalCount).isZero();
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

    private void assertFinalizationNotCommitted(ProposalId proposalId) {
        assertThat(storedStatus(proposalId)).isEqualTo("UNDER_UNDERWRITING");

        var underwritingCase = caseRepository.findByProposalId(proposalId).orElseThrow();

        assertThat(underwritingCase.hasActiveAttempt()).isTrue();

        assertThat(underwritingCase.isCompleted()).isFalse();

        assertThat(offerCount(proposalId)).isZero();

        assertThat(eventCount(proposalId, "UNDERWRITING_ASSESSMENT_COMPLETED")).isZero();

        assertThat(eventCount(proposalId, "INSURANCE_OFFER_CREATED")).isZero();

        assertThat(attemptHistoryCount(proposalId)).isEqualTo(1);
    }

}
