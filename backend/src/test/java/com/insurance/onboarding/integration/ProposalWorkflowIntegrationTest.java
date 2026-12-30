package com.insurance.onboarding.integration;

import com.insurance.onboarding.application.proposal.CreateDraftCommand;
import com.insurance.onboarding.integration.support.ProposalTestData;

import com.insurance.onboarding.integration.support.TestDatabaseCleaner;
import com.insurance.onboarding.application.auth.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Execution(ExecutionMode.SAME_THREAD)
class ProposalWorkflowIntegrationTest {
    private static final String BASE_PATH = "/api/proposals";

    private static final String REFERENCE_HEADER = "X-Application-Reference";

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    /**
     * Clear only the isolated test database.
     *
     * The database-name guard prevents accidental
     * deletion of development application records.
     */
    @Autowired
    private AuthService auth;

    private AuthService.Session account;

    @BeforeEach
    void resetTestDatabase() throws Exception {
        TestDatabaseCleaner.clean(dataSource, jdbcTemplate);
        account = auth.register("Synthetic Account", "owner@example.test", "test-password-123");
    }

    @FunctionalInterface
    private interface CheckedOperation {
        void run() throws Exception;
    }

    @Test
    void shouldCorrectAndResubmitInvalidApplication()
            throws Exception {
        CreateDraftCommand valid = ProposalTestData.validProposal();

        CreateDraftCommand invalid = ProposalTestData.withFinancialDetails(valid, "50000", "3000000");

        // First submission: INVALID.
        var firstSubmission = request("POST", "/submissions", null, invalid);

        assertEquals(201, firstSubmission.statusCode());

        JsonNode firstBody = parse(firstSubmission);

        assertEquals("INVALID", firstBody.get("status").asString());

        String reference = firstBody.get("applicationReference").asString();
        var originalHistory = storedHistorySnapshots();
        assertEquals(2, originalHistory.size());
        assertEquals("INVALID", parse(request("GET", "", null, null)).get(0).get("status").asString());
        assertEquals(409, request("POST", "/drafts", null, valid).statusCode());

        // Resume: previously recorded errors restored.
        var resumeResponse = request("GET", "/current", reference, null);

        assertEquals(200, resumeResponse.statusCode());

        JsonNode resumed = parse(resumeResponse);

        assertEquals(Set.of("V3", "V6"), ruleCodes(resumed.get("validationErrors")));

        // Reopen: INVALID -> DRAFT.
        var reopenResponse = request("POST", "/current/reopening", reference, null);

        assertEquals(200, reopenResponse.statusCode());

        assertEquals("DRAFT", parse(reopenResponse).get("status").asString());

        // Correct and submit: DRAFT -> VALIDATED.
        var secondSubmission = request("POST", "/current/submission", reference, valid);

        assertEquals(200, secondSubmission.statusCode());

        JsonNode secondBody = parse(secondSubmission);

        assertTrue(secondBody.get("persisted").asBoolean());

        assertEquals("VALIDATED", secondBody.get("status").asString());

        assertEquals(0, secondBody.get("errors").size());

        // The original proposal and reference must be reused.
        assertEquals(1L, countProposals());
        assertEquals(1L, countStoredReferences());

        assertEquals(
                List.of(
                        "SUBMITTED",
                        "VALIDATION_FAILED",
                        "REOPENED_FOR_CORRECTION",
                        "SUBMITTED",
                        "VALIDATION_PASSED"
                ),
                historyEvents()
        );

        var finalResume = request("GET", "/current", reference, null);

        assertEquals(200, finalResume.statusCode());

        JsonNode finalBody = parse(finalResume);

        assertEquals("VALIDATED", finalBody.get("status").asString());

        assertEquals(0, finalBody.get("validationErrors").size());

        assertEquals(5, finalBody.get("history").size());
        var correctedHistory = storedHistorySnapshots();
        assertEquals(5, correctedHistory.size());
        assertEquals(originalHistory, correctedHistory.subList(0, 2));
    }

    @Test
    void shouldRejectUnauthorizedApplicationAccess()
            throws Exception {
        var submitted = request("POST", "/submissions", null, ProposalTestData.validProposal());

        assertEquals(201, submitted.statusCode());

        String incorrectReference = "TL-" + "A".repeat(22);

        var unauthorized = request("GET", "/current", incorrectReference, null);

        assertEquals(404, unauthorized.statusCode());

        JsonNode body = parse(unauthorized);

        assertFalse(body.has("details"));
        assertFalse(body.has("history"));
        assertFalse(body.has("validationErrors"));

        assertEquals(1L, countProposals());
    }

    @Test
    void shouldListOnlyOwnedApplicationsEvenWhenApplicantDetailsMatch() throws Exception {
        var command = ProposalTestData.validProposal();
        var other = auth.register("Other Account", "another@example.test", "test-password-123");
        assertEquals(401, request("GET", "", null, null, null).statusCode());
        assertEquals(0, parse(request("GET", "", null, null, other)).size());
        assertEquals(403, request("POST", "/contact-check", null, command).statusCode());

        String first = createSavedDraft(command);
        var submitted = request("POST", "/submissions", null, command, other);
        assertEquals(201, submitted.statusCode());
        String second = parse(submitted).get("applicationReference").asString();
        assertNotEquals(first, second);

        var ownList = request("GET", "", null, null);
        assertEquals(200, ownList.statusCode());
        assertEquals("no-store", ownList.headers().firstValue("Cache-Control").orElseThrow());
        var ownRows = parse(ownList);
        assertEquals(1, ownRows.size());
        assertEquals(first, ownRows.get(0).get("applicationReference").asString());
        assertEquals("DRAFT", ownRows.get(0).get("status").asString());
        assertFalse(ownRows.get(0).has("details"));
        assertFalse(ownRows.get(0).has("history"));

        var otherRows = parse(request("GET", "", null, null, other));
        assertEquals(1, otherRows.size());
        assertEquals(second, otherRows.get(0).get("applicationReference").asString());
        assertEquals(404, request("GET", "/current", first, null, other).statusCode());
        assertEquals(404, request("PUT", "/current/draft", first, command, other).statusCode());
        assertEquals(2L, countProposals());
    }

    @Test
    void shouldAllowNewDraftAfterWithdrawal()
            throws Exception {
        CreateDraftCommand command = ProposalTestData.validProposal();

        String reference = createSavedDraft(command);

        var withdrawn = request("POST", "/current/withdrawal", reference, Map.of("reasonCode", "APPLY_LATER"));

        assertEquals(200, withdrawn.statusCode());

        assertEquals("WITHDRAWN", parse(withdrawn).get("status").asString());

        String newReference = createSavedDraft(command);

        assertNotEquals(reference, newReference);

        assertEquals(2L, countProposals());
        assertEquals(2L, countStoredReferences());

        assertEquals(1L, countProposalsWithStatus("WITHDRAWN"));

        assertEquals(1L, countProposalsWithStatus("DRAFT"));
        var rows = parse(request("GET", "", null, null));
        assertEquals(2, rows.size());
        assertEquals(newReference, rows.get(0).get("applicationReference").asString());
        assertEquals(reference, rows.get(1).get("applicationReference").asString());
        assertEquals(200, request("GET", "/current", reference, null).statusCode());
    }

    @Test
    void shouldExpireInactiveDraftWhenResumed()
            throws Exception {
        String reference = createSavedDraft(ProposalTestData.validProposal());

        makeDraftInactive();
        assertEquals("EXPIRED", parse(request("GET", "", null, null)).get(0).get("status").asString());
        assertEquals("DRAFT", storedStatus(), "List must not write expiry");

        var response = request("GET", "/current", reference, null);

        assertEquals(
                200,
                response.statusCode(),
                () -> "Unexpected response: " + response.body()
        );

        assertEquals("EXPIRED", parse(response).get("status").asString());

        assertEquals("EXPIRED", storedStatus());

        assertEquals(List.of("DRAFT_CREATED", "DRAFT_EXPIRED"), historyEvents());

        // Repeated resume must not add another expiration event.
        var secondResume = request("GET", "/current", reference, null);

        assertEquals(200, secondResume.statusCode());

        assertEquals("EXPIRED", parse(secondResume).get("status").asString());

        assertEquals(List.of("DRAFT_CREATED", "DRAFT_EXPIRED"), historyEvents());

        createSavedDraft(ProposalTestData.validProposal());
        makeDraftInactive();
        createSavedDraft(ProposalTestData.validProposal());
        assertEquals(1L, countProposalsWithStatus("DRAFT"));
        assertEquals(2L, countProposalsWithStatus("EXPIRED"));
    }

    @Test
    void shouldRollBackExistingDraftSubmissionWhenHistoryFails()
            throws Exception {
        var original = ProposalTestData.validProposal();

        String reference = createSavedDraft(original);

        String before = storedProposalSnapshot();

        var historyBefore = storedHistorySnapshots();

        String referenceBefore = storedReference();

        var changed = ProposalTestData.withFinancialDetails(original, "700000", "1200000");

        withValidationHistoryFailure(() -> {
            var response = request("POST", "/current/submission", reference, changed);

            assertEquals(500, response.statusCode());

            assertEquals(1L, countProposals());
            assertEquals(1L, countStoredReferences());

            assertEquals("DRAFT", storedStatus());

            assertEquals(before, storedProposalSnapshot());

            assertEquals(historyBefore, storedHistorySnapshots());

            assertEquals(referenceBefore, storedReference());
        });

        // The proposal must remain usable after rollback.
        var retry = request("POST", "/current/submission", reference, changed);

        assertEquals(200, retry.statusCode());

        assertEquals("VALIDATED", parse(retry).get("status").asString());
    }

    @Test
    void shouldUpdateAndSubmitTheSameSavedDraft()
            throws Exception {
        var command = ProposalTestData.validProposal();

        var draftResponse = request("POST", "/drafts", null, command);
        assertEquals(201, draftResponse.statusCode());
        var draftReceipt = parse(draftResponse);
        assertEquals("DRAFT", draftReceipt.path("status").asString());
        String reference = draftReceipt.path("applicationReference").asString();
        assertFalse(reference.isBlank());
        Instant createdAt = Instant.parse(draftReceipt.path("createdAt").asString());

        assertEquals(reference, storedReference());
        assertEquals(account.user().id(), jdbcTemplate.queryForObject("SELECT owner_user_id FROM proposals", java.util.UUID.class));
        assertTrue(storedHistorySnapshots().stream().noneMatch(row -> row.contains(reference)));
        var updatedDraft = ProposalTestData.withFinancialDetails(command, "720000", "1200000");
        var updateResponse = request("PUT", "/current/draft", reference, updatedDraft);
        assertEquals(200, updateResponse.statusCode());
        var resumed = request("GET", "/current", reference, null);
        assertEquals(200, resumed.statusCode());
        var resumedDraft = parse(resumed);
        assertEquals(createdAt, Instant.parse(resumedDraft.path("createdAt").asString()));
        var firstEvent = resumedDraft.path("history").path(0);
        assertEquals("DRAFT_CREATED", firstEvent.path("eventType").asString());
        assertEquals(createdAt, Instant.parse(firstEvent.path("occurredAt").asString()));
        assertFalse(firstEvent.has("details"));
        assertFalse(firstEvent.has("proposalId"));
        assertFalse(resumed.body().contains(reference));
        var details = resumedDraft.path("details");
        assertEquals(720000, details.path("applicantDetails").path("annualIncome").asInt());
        assertEquals(1200000, details.path("coverageRequirements").path("sumAssured").asInt());

        var response = request("POST", "/current/submission", reference, updatedDraft);

        assertEquals(200, response.statusCode());

        JsonNode body = parse(response);

        assertEquals("VALIDATED", body.get("status").asString());

        assertTrue(body.get("persisted").asBoolean());

        assertEquals(1L, countProposals());
        assertEquals(1L, countStoredReferences());

        assertEquals(reference, storedReference());

        assertEquals(List.of("DRAFT_CREATED", "SUBMITTED", "VALIDATION_PASSED"), historyEvents());
    }

    private HttpResponse<String> request(
            String method,
            String path,
            String reference,
            Object body
    ) throws Exception {
        return request(method, path, reference, body, account);
    }

    private HttpResponse<String> request(
            String method, String path, String reference, Object body, AuthService.Session owner
    ) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder().uri(URI.create(
                                "http://localhost:"
                                        + port
                                        + BASE_PATH
                                        + path
                        ))
                        .timeout(Duration.ofSeconds(15))
                        .header("Accept", "application/json");
        if (owner != null) builder.header("Authorization", "Bearer " + owner.token());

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

    private Set<String> ruleCodes(JsonNode errors) {
        Set<String> rules = new HashSet<>();

        for (JsonNode error : errors) {
            rules.add(error.get("ruleCode").asString());
        }

        return rules;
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

    private String storedStatus() {
        return jdbcTemplate.queryForObject("SELECT status FROM proposals", String.class);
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

    private String storedProposalSnapshot() {
        return jdbcTemplate.queryForObject(
                """
                SELECT to_jsonb(p)::text
                FROM proposals p
                """,
                String.class
        );
    }

    private List<String> storedHistorySnapshots() {
        return jdbcTemplate.queryForList(
                """
                SELECT to_jsonb(h)::text
                FROM decision_history h
                ORDER BY id
                """,
                String.class
        );
    }

    private String storedReference() {
        return jdbcTemplate.queryForObject(
                """
                SELECT application_reference
                FROM proposals
                """,
                String.class
        );
    }

    private String createSavedDraft(CreateDraftCommand command) throws Exception {
        var response = request("POST", "/drafts", null, command);

        assertEquals(201, response.statusCode());

        JsonNode body = parse(response);

        assertEquals("DRAFT", body.get("status").asString());

        String reference = body.get("applicationReference").asString();

        assertFalse(reference.isBlank());

        return reference;
    }

    /**
     * Simulates inactivity without waiting for
     * the actual 30-day expiration period.
     *
     * Only used against the isolated test database.
     */
    private void makeDraftInactive() {
        int updated = jdbcTemplate.update(
                """
                UPDATE proposals
                SET created_at =
                        CURRENT_TIMESTAMP - INTERVAL '32 days',
                    updated_at =
                        CURRENT_TIMESTAMP - INTERVAL '31 days'
                WHERE status = 'DRAFT'
                """
        );

        assertEquals(1, updated, "Expected exactly one draft in this test");
    }

    /**
     * Introduces a temporary database constraint that
     * rejects successful validation history events.
     *
     * This must only run against an isolated test database.
     * The constraint is removed even when assertions fail.
     */
    private void withValidationHistoryFailure(CheckedOperation operation) throws Exception {
        jdbcTemplate.execute(
                """
                ALTER TABLE decision_history
                ADD CONSTRAINT test_reject_validation_passed
                CHECK (event_type <> 'VALIDATION_PASSED')
                NOT VALID
                """
        );

        try {
            operation.run();
        } finally {
            jdbcTemplate.execute(
                    """
                    ALTER TABLE decision_history
                    DROP CONSTRAINT test_reject_validation_passed
                    """
            );
        }
    }
}
