package com.insurance.onboarding.integration;

import com.insurance.onboarding.application.auth.AuthService;
import com.insurance.onboarding.integration.support.ProposalTestData;
import com.insurance.onboarding.integration.support.TestDatabaseCleaner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AuthOwnershipIntegrationTest {
    private static final String PASSWORD = "synthetic-password";
    private static final String CURRENT = "/api/proposals/current";
    private static final String DRAFTS = "/api/proposals/drafts";

    @LocalServerPort private int port;
    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate database;
    @Autowired private JwtEncoder encoder;
    @Autowired private PasswordEncoder passwords;
    @Autowired private JsonMapper json;

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @BeforeEach
    void resetDatabase() throws Exception {
        TestDatabaseCleaner.clean(dataSource, database);
    }

    @Test
    void registrationHashesPasswordAndImmediatelyAuthenticates() throws Exception {
        var response = register("Someone Else", "  OWNER@EXAMPLE.TEST  ");
        assertThat(response.statusCode()).isEqualTo(201);
        var session = json.readTree(response.body());
        assertThat(session.path("user").path("fullName").asString()).isEqualTo("Someone Else");
        assertThat(session.path("user").size()).isEqualTo(2);
        assertThat(session.size()).isEqualTo(2);
        String hash = database.queryForObject("SELECT password_hash FROM app_users WHERE email = 'owner@example.test'", String.class);
        assertThat(hash).isNotEqualTo(PASSWORD);
        assertThat(passwords.matches(PASSWORD, hash)).isTrue();

        var draft = request("POST", DRAFTS, session.path("token").asString(), null, ProposalTestData.validProposal());
        assertThat(draft.statusCode()).isEqualTo(201);
        assertThat(database.queryForObject("SELECT owner_user_id FROM proposals", UUID.class).toString())
                .isEqualTo(session.path("user").path("id").asString());
        assertThat(database.queryForObject("SELECT full_name FROM proposals", String.class)).isNotEqualTo("Someone Else");
        assertThat(database.queryForObject("SELECT application_reference FROM proposals", String.class))
                .isEqualTo(json.readTree(draft.body()).path("applicationReference").asString());
    }

    @Test
    void rejectsDuplicateNormalizedEmail() throws Exception {
        assertThat(register("First Account", "owner@example.test").statusCode()).isEqualTo(201);
        var duplicate = register("Other Account", " OWNER@EXAMPLE.TEST ");
        assertThat(duplicate.statusCode()).isEqualTo(409);
        assertThat(json.readTree(duplicate.body()).path("code").asString()).isEqualTo("EMAIL_ALREADY_REGISTERED");
        assertThat(database.queryForObject("SELECT COUNT(*) FROM app_users", Long.class)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid email", "bcrypt limit"})
    void rejectsInvalidRegistration(String invalid) throws Exception {
        var response = request("POST", "/api/auth/register", null, null, Map.of(
                "fullName", "Example Account", "email", invalid.equals("invalid email") ? "not-an-email" : "owner@example.test",
                "password", invalid.equals("bcrypt limit") ? "\u00e9".repeat(37) : PASSWORD
        ));
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(database.queryForObject("SELECT COUNT(*) FROM app_users", Long.class)).isZero();
    }

    @Test
    void loginNormalizesEmailAndReturnsSameAccount() throws Exception {
        var registered = json.readTree(register("Example Account", "owner@example.test").body());
        var login = request("POST", "/api/auth/login", null, null,
                Map.of("email", " OWNER@EXAMPLE.TEST ", "password", PASSWORD));
        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(json.readTree(login.body()).path("user")).isEqualTo(registered.path("user"));
    }

    @Test
    void unknownEmailAndIncorrectPasswordHaveSameUnauthorizedResponse() throws Exception {
        assertThat(register("Example Account", "owner@example.test").statusCode()).isEqualTo(201);
        var wrongPassword = request("POST", "/api/auth/login", null, null,
                Map.of("email", "owner@example.test", "password", "incorrect-password"));
        var unknown = request("POST", "/api/auth/login", null, null,
                Map.of("email", "unknown@example.test", "password", "incorrect-password"));
        var malformed = request("POST", "/api/auth/login", null, null,
                Map.of("email", "bad" + (char) 0 + "@example.test", "password", "incorrect-password"));
        assertThat(malformed.statusCode()).isEqualTo(401);
        assertThat(json.readTree(malformed.body())).isEqualTo(json.readTree(wrongPassword.body()));
        assertThat(wrongPassword.statusCode()).isEqualTo(401);
        assertThat(unknown.statusCode()).isEqualTo(401);
        assertThat(json.readTree(unknown.body())).isEqualTo(json.readTree(wrongPassword.body()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "signature", "expired", "issuer", "subject", "no expiry", "missing subject"})
    void protectedApiRejectsMissingOrInvalidBearerToken(String scenario) throws Exception {
        String token = scenario.equals("missing") ? null : tokenFor(scenario);
        assertThat(request("POST", DRAFTS, token, null, ProposalTestData.validProposal()).statusCode()).isEqualTo(401);
        assertThat(database.queryForObject("SELECT COUNT(*) FROM proposals", Long.class)).isZero();
    }

    @Test
    void onlyTheOwnerCanReadOrMutateAnApplication() throws Exception {
        String owner = registerAndGetToken("owner@example.test");
        String other = registerAndGetToken("other@example.test");
        String reference = createDraft(owner);

        assertThat(request("GET", CURRENT, owner, reference, null).statusCode()).isEqualTo(200);
        var denied = request("GET", CURRENT, other, reference, null);
        assertThat(denied.statusCode()).isEqualTo(404);
        assertThat(denied.body()).doesNotContain("fullName", "phoneNumber");
        assertThat(json.readTree(denied.body()).path("code").asString()).isEqualTo("PROPOSAL_NOT_FOUND");

        var mutation = request("POST", CURRENT + "/withdrawal", other, reference, Map.of("reasonCode", "APPLY_LATER"));
        assertThat(mutation.statusCode()).isEqualTo(404);
        assertThat(database.queryForObject("SELECT status FROM proposals", String.class)).isEqualTo("DRAFT");
    }

    @Test
    void bothCreationRoutesRespectOpenApplicationAndTerminalHistory() throws Exception {
        String owner = registerAndGetToken("owner@example.test");
        String previous = createDraft(owner);
        var differentApplicant = differentApplicant();
        for (String endpoint : List.of(DRAFTS, "/api/proposals/submissions")) {
            var blocked = request("POST", endpoint, owner, null, differentApplicant);
            assertThat(blocked.statusCode()).isEqualTo(409);
            assertThat(json.readTree(blocked.body()).path("code").asString()).isEqualTo("ACCOUNT_OPEN_PROPOSAL");
        }
        assertThat(request("POST", CURRENT + "/withdrawal", owner, previous, Map.of("reasonCode", "APPLY_LATER"))
                .statusCode()).isEqualTo(200);
        var next = createDraft(owner);
        assertThat(next).isNotEqualTo(previous);
        assertThat(request("GET", CURRENT, owner, previous, null).statusCode()).isEqualTo(200);
    }

    @Test
    void expiredDraftReleasesAccountForADifferentApplicant() throws Exception {
        String owner = registerAndGetToken("owner@example.test");
        String old = createDraft(owner);
        database.update("UPDATE proposals SET created_at = now() - interval '32 days', updated_at = now() - interval '31 days'");
        var response = request("POST", DRAFTS, owner, null, differentApplicant());
        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(database.queryForObject("SELECT status FROM proposals WHERE application_reference = ?", String.class, old))
                .isEqualTo("EXPIRED");
    }

    private Object differentApplicant() {
        var applicant = json.valueToTree(ProposalTestData.validProposal());
        return ((tools.jackson.databind.node.ObjectNode) applicant)
                .put("fullName", "Another Synthetic Applicant")
                .put("email", "different@example.test")
                .put("phoneNumber", "9123456789");
    }

    private String tokenFor(String scenario) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(scenario.equals("issuer") ? "another-issuer" : AuthService.ISSUER)
                .issuedAt(now.minusSeconds(120));
        if (!scenario.equals("missing subject")) {
            claims.subject(scenario.equals("subject") ? "not-a-uuid" : UUID.randomUUID().toString());
        }
        if (!scenario.equals("no expiry")) {
            claims.expiresAt(scenario.equals("expired") ? now.minusSeconds(90) : now.plusSeconds(300));
        }
        JwtEncoder signer = scenario.equals("signature")
                ? NimbusJwtEncoder.withSecretKey(new SecretKeySpec(new byte[32], "HmacSHA256"))
                        .algorithm(MacAlgorithm.HS256).build()
                : encoder;
        return signer.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

    private String createDraft(String token) throws Exception {
        var response = request("POST", DRAFTS, token, null, ProposalTestData.validProposal());
        assertThat(response.statusCode()).isEqualTo(201);
        return json.readTree(response.body()).path("applicationReference").asString();
    }

    private String registerAndGetToken(String email) throws Exception {
        var response = register("Example Account", email);
        assertThat(response.statusCode()).isEqualTo(201);
        return json.readTree(response.body()).path("token").asString();
    }

    private HttpResponse<String> register(String name, String email) throws Exception {
        return request("POST", "/api/auth/register", null, null,
                Map.of("fullName", name, "email", email, "password", PASSWORD));
    }

    private HttpResponse<String> request(String method, String path, String token, String reference, Object body)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).timeout(Duration.ofSeconds(15));
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (reference != null) builder.header("X-Application-Reference", reference);
        if (body != null) builder.header("Content-Type", "application/json");
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body));
        return client.send(builder.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
    }
}
