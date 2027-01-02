package com.finflow.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import com.finflow.common.correlation.CorrelationId;
import com.finflow.identity.iam.service.NotificationPort;
import com.finflow.identity.shared.outbox.OutboxEventWriter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** End-to-end PostgreSQL 18 tests for FR-ORG-001 registration, rollback atomicity, and FR-IDENTITY-002 verification. */
@ExtendWith(OutputCaptureExtension.class)
class OrganizationRegistrationIT extends AbstractPostgresIT {

    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @LocalServerPort
    private int port;

    @MockitoSpyBean
    private NotificationPort notificationPort;

    @MockitoSpyBean
    private OutboxEventWriter outboxEventWriter;

    @AfterEach
    void resetSpies() {
        reset(notificationPort, outboxEventWriter);
    }

    @Test
    void registersOrgHeadOfficeOwnerRoleTokenAuditAndOutboxAtomically(CapturedOutput output) throws Exception {
        String email = "owner-" + UUID.randomUUID() + "@finflow.test";
        String password = "quiet lantern river stone";
        String correlationId = "reg-corr-" + UUID.randomUUID();
        String payload = registrationJson("Acme Traders Pvt Ltd", "ABCDE1234F", "24ABCDE1234F1Z5", "24", email, password);

        HttpResponse<String> response = post("/api/v1/organizations", payload, correlationId);

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.headers().firstValue("ETag")).contains("\"0\"");
        assertThat(response.headers().firstValue("Location")).contains("/api/v1/organization");
        assertThat(response.headers().firstValue(CorrelationId.HEADER)).contains(correlationId);

        JsonNode body = objectMapper.readTree(response.body());
        UUID orgId = UUID.fromString(body.get("organizationId").asString());
        UUID headOfficeId = UUID.fromString(body.get("headOfficeBranchId").asString());
        UUID ownerId = UUID.fromString(body.get("ownerUserId").asString());

        assertThat(body.get("headOfficeCode").asString()).isEqualTo("HO");
        assertThat(body.get("ownerStatus").asString()).isEqualTo("UNVERIFIED");
        assertThat(body.get("baseCurrency").asString()).isEqualTo("INR");
        assertThat(body.get("fiscalYearStartMonth").asInt()).isEqualTo(4);
        assertThat(body.get("timeZone").asString()).isEqualTo("Asia/Kolkata");
        assertThat(body.get("locale").asString()).isEqualTo("en-IN");

        ArgumentCaptor<String> rawTokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationPort).sendEmailVerification(eq(email), eq("Anita Sharma"), rawTokenCaptor.capture(), any());
        String rawToken = rawTokenCaptor.getValue();
        assertThat(rawToken).hasSize(43);

        // No-op adapter must never log raw token, password, or clear-text email.
        assertThat(output.getOut())
                .contains("NOT_SENT_NOOP_ADAPTER")
                .doesNotContain(rawToken)
                .doesNotContain(password)
                .doesNotContain(email);

        try (Connection conn = migratorConnection()) {
            assertThat(count(conn, "SELECT count(*) FROM organization WHERE id = ? AND default_branch_id = ? AND contact_email = ? AND contact_phone = ?",
                    orgId, headOfficeId, "ops@acme.test", "+91-9876543210")).isEqualTo(1);
            assertThat(count(conn, "SELECT count(*) FROM branch WHERE id = ? AND organization_id = ? AND head_office = true AND status = 'ACTIVE' AND code = 'HO'",
                    headOfficeId, orgId)).isEqualTo(1);
            assertThat(count(conn, "SELECT count(*) FROM app_user WHERE id = ? AND organization_id = ? AND status = 'UNVERIFIED' AND branch_id = ?",
                    ownerId, orgId, headOfficeId)).isEqualTo(1);
            assertThat(queryString(conn, "SELECT password_hash FROM app_user WHERE id = ?", ownerId))
                    .startsWith("$2a$12$");
            assertThat(count(conn, "SELECT count(*) FROM user_role WHERE organization_id = ? AND user_id = ? AND role = 'ORG_OWNER'",
                    orgId, ownerId)).isEqualTo(1);
            assertThat(count(conn, "SELECT count(*) FROM one_time_token WHERE organization_id = ? AND user_id = ? AND purpose = 'EMAIL_VERIFICATION' AND octet_length(token_hash) = 32 AND used_at IS NULL",
                    orgId, ownerId)).isEqualTo(1);
            assertThat(count(conn, "SELECT count(*) FROM audit_log WHERE organization_id = ? AND action IN ('ORGANIZATION_REGISTERED', 'USER_CREATED') AND correlation_id = ?",
                    orgId, correlationId)).isEqualTo(2);
            assertThat(queryString(conn, "SELECT after_values::text FROM audit_log WHERE organization_id = ? AND action = 'USER_CREATED'", orgId))
                    .doesNotContain(email)
                    .doesNotContain(password)
                    .doesNotContain(rawToken)
                    .contains("o***@finflow.test");
            assertThat(queryString(conn, "SELECT after_values::text FROM audit_log WHERE organization_id = ? AND action = 'ORGANIZATION_REGISTERED'", orgId))
                    .doesNotContain("ops@acme.test")
                    .doesNotContain("9876543210")
                    .doesNotContain("SG Highway")
                    .contains("o***@acme.test")
                    .contains("***210");
            assertThat(count(conn, "SELECT count(*) FROM outbox_event WHERE organization_id = ? AND event_type IN ('OrganizationRegistered', 'UserCreated') AND correlation_id = ? AND event_version = 1",
                    orgId, correlationId)).isEqualTo(2);
        }
    }

    @Test
    void rollsBackAllTablesWhenOutboxWriteFails() throws Exception {
        String legalName = "Rollback Corp " + UUID.randomUUID();
        String email = "rollback-" + UUID.randomUUID() + "@finflow.test";
        doThrow(new RuntimeException("simulated outbox failure"))
                .when(outboxEventWriter)
                .write(any(), eq("User"), any(), eq("UserCreated"), anyInt(), any(), anyString(), anyString());

        HttpResponse<String> response = post(
                "/api/v1/organizations",
                registrationJson(legalName, "ABCDE1234F", "24ABCDE1234F1Z5", "24", email, "quiet lantern river stone"),
                "corr-rollback-1");

        assertThat(response.statusCode()).isEqualTo(500);
        try (Connection conn = migratorConnection()) {
            assertThat(count(conn, "SELECT count(*) FROM organization WHERE legal_name = ?", legalName)).isZero();
            assertThat(count(conn, "SELECT count(*) FROM branch WHERE organization_id IN (SELECT id FROM organization WHERE legal_name = ?)", legalName)).isZero();
            assertThat(count(conn, "SELECT count(*) FROM app_user WHERE email = ?", email)).isZero();
            assertThat(count(conn, "SELECT count(*) FROM user_role WHERE user_id IN (SELECT id FROM app_user WHERE email = ?)", email)).isZero();
            assertThat(count(conn, "SELECT count(*) FROM one_time_token WHERE user_id IN (SELECT id FROM app_user WHERE email = ?)", email)).isZero();
            assertThat(count(conn, "SELECT count(*) FROM audit_log WHERE correlation_id = ?", "corr-rollback-1")).isZero();
            assertThat(count(conn, "SELECT count(*) FROM outbox_event WHERE correlation_id = ?", "corr-rollback-1")).isZero();
        }
        verify(notificationPort, org.mockito.Mockito.never())
                .sendEmailVerification(anyString(), anyString(), anyString(), any());
    }

    @Test
    void rejectsDuplicateEmailIgnoringCaseAndLeavesNoOrphanOrganization() throws Exception {
        String email = "dup-" + UUID.randomUUID() + "@finflow.test";
        HttpResponse<String> first = post(
                "/api/v1/organizations",
                registrationJson("First Dup Org", null, null, "24", email, "quiet lantern river stone"),
                "corr-dup-1");
        assertThat(first.statusCode()).isEqualTo(201);

        String secondLegalName = "Second Dup Org " + UUID.randomUUID();
        HttpResponse<String> second = post(
                "/api/v1/organizations",
                registrationJson(secondLegalName, null, null, "24", email.toUpperCase(), "another quiet forest path"),
                "corr-dup-2");
        assertThat(second.statusCode()).isEqualTo(409);
        assertThat(objectMapper.readTree(second.body()).get("code").asString()).isEqualTo("EMAIL_ALREADY_EXISTS");

        try (Connection conn = migratorConnection()) {
            assertThat(count(conn, "SELECT count(*) FROM organization WHERE legal_name = ?", secondLegalName)).isZero();
            assertThat(count(conn, "SELECT count(*) FROM audit_log WHERE correlation_id = ?", "corr-dup-2")).isZero();
            assertThat(count(conn, "SELECT count(*) FROM outbox_event WHERE correlation_id = ?", "corr-dup-2")).isZero();
        }
    }

    @Test
    void rejectsInvalidGstinPanStateCodeAndWeakPasswordWith422() throws Exception {
        List<String[]> cases = List.of(
                new String[]{registrationJson("Bad GSTIN", "ABCDE1234F", "123456789012345", "24",
                        "u1-" + UUID.randomUUID() + "@finflow.test", "quiet lantern river stone"), "INVALID_GSTIN"},
                new String[]{registrationJson("Bad PAN", "INVALID123", null, "24",
                        "u2-" + UUID.randomUUID() + "@finflow.test", "quiet lantern river stone"), "INVALID_PAN"},
                new String[]{registrationJson("Bad State", null, null, "98",
                        "u3-" + UUID.randomUUID() + "@finflow.test", "quiet lantern river stone"), "INVALID_STATE_CODE"},
                new String[]{registrationJson("Weak Pass", null, null, "24",
                        "u4-" + UUID.randomUUID() + "@finflow.test", "shortpass12"), "WEAK_PASSWORD"});

        for (String[] testCase : cases) {
            HttpResponse<String> response = post("/api/v1/organizations", testCase[0], "corr-invalid");
            assertThat(response.statusCode()).isEqualTo(422);
            assertThat(objectMapper.readTree(response.body()).get("code").asString()).isEqualTo(testCase[1]);
        }
    }

    @Test
    void verifiesEmailSupportsResendAndRejectsReusedOrExpiredTokens() throws Exception {
        String email = "verify-" + UUID.randomUUID() + "@finflow.test";
        HttpResponse<String> regResponse = post(
                "/api/v1/organizations",
                registrationJson("Verify Org", null, null, "24", email, "quiet lantern river stone"),
                "corr-ver-1");
        assertThat(regResponse.statusCode()).isEqualTo(201);
        UUID ownerId = UUID.fromString(objectMapper.readTree(regResponse.body()).get("ownerUserId").asString());

        ArgumentCaptor<String> firstTokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationPort).sendEmailVerification(eq(email), anyString(), firstTokenCaptor.capture(), any());
        String firstToken = firstTokenCaptor.getValue();

        // Resend replaces the previous unused token.
        reset(notificationPort);
        doNothing().when(notificationPort).sendEmailVerification(anyString(), anyString(), anyString(), any());
        HttpResponse<String> resend = post("/api/v1/auth/verify-email/resend",
                "{\"email\":\"" + email.toUpperCase() + "\"}", "corr-ver-2");
        assertThat(resend.statusCode()).isEqualTo(202);

        ArgumentCaptor<String> secondTokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationPort).sendEmailVerification(eq(email), anyString(), secondTokenCaptor.capture(), any());
        String secondToken = secondTokenCaptor.getValue();

        HttpResponse<String> oldTokenAttempt = post("/api/v1/auth/verify-email",
                "{\"token\":\"" + firstToken + "\"}", "corr-ver-3");
        assertThat(oldTokenAttempt.statusCode()).isEqualTo(422);
        assertThat(objectMapper.readTree(oldTokenAttempt.body()).get("code").asString())
                .isEqualTo("TOKEN_INVALID_OR_EXPIRED");

        // Force expiration on the second token and verify it is rejected.
        try (Connection conn = migratorConnection();
                PreparedStatement ps = conn.prepareStatement(
                        "UPDATE one_time_token SET expires_at = ? WHERE user_id = ? AND used_at IS NULL")) {
            ps.setTimestamp(1, Timestamp.from(Instant.now().minus(1, ChronoUnit.MINUTES)));
            ps.setObject(2, ownerId);
            ps.executeUpdate();
        }
        HttpResponse<String> expiredAttempt = post("/api/v1/auth/verify-email",
                "{\"token\":\"" + secondToken + "\"}", "corr-ver-4");
        assertThat(expiredAttempt.statusCode()).isEqualTo(422);

        // Resend again and complete verification.
        reset(notificationPort);
        doNothing().when(notificationPort).sendEmailVerification(anyString(), anyString(), anyString(), any());
        HttpResponse<String> resendAgain = post("/api/v1/auth/verify-email/resend",
                "{\"email\":\"" + email + "\"}", "corr-ver-5");
        assertThat(resendAgain.statusCode()).isEqualTo(202);

        ArgumentCaptor<String> thirdTokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationPort).sendEmailVerification(eq(email), anyString(), thirdTokenCaptor.capture(), any());
        String thirdToken = thirdTokenCaptor.getValue();

        HttpResponse<String> verified = post("/api/v1/auth/verify-email",
                "{\"token\":\"" + thirdToken + "\"}", "corr-ver-6");
        assertThat(verified.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(verified.body()).get("status").asString()).isEqualTo("ACTIVE");

        // Reuse fails with 422.
        HttpResponse<String> reused = post("/api/v1/auth/verify-email",
                "{\"token\":\"" + thirdToken + "\"}", "corr-ver-7");
        assertThat(reused.statusCode()).isEqualTo(422);

        // Unknown and already-active emails return the identical 202 body.
        HttpResponse<String> unknownResend = post("/api/v1/auth/verify-email/resend",
                "{\"email\":\"missing-" + UUID.randomUUID() + "@finflow.test\"}", "corr-ver-8");
        HttpResponse<String> activeResend = post("/api/v1/auth/verify-email/resend",
                "{\"email\":\"" + email + "\"}", "corr-ver-9");
        assertThat(unknownResend.statusCode()).isEqualTo(202);
        assertThat(activeResend.statusCode()).isEqualTo(202);
        assertThat(unknownResend.body()).isEqualTo(resend.body());
        assertThat(activeResend.body()).isEqualTo(resend.body());
    }

    private HttpResponse<String> post(String path, String jsonBody, String correlationId)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .header(CorrelationId.HEADER, correlationId)
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String registrationJson(
            String legalName, String pan, String gstin, String stateCode, String email, String password) {
        String panField = pan == null ? "null" : "\"" + pan + "\"";
        String gstinField = gstin == null ? "null" : "\"" + gstin + "\"";
        return """
                {
                  "legalName": "%s",
                  "tradeName": "Acme",
                  "pan": %s,
                  "gstin": %s,
                  "address": "101 SG Highway, Ahmedabad",
                  "stateCode": "%s",
                  "contactEmail": "ops@acme.test",
                  "contactPhone": "+91-9876543210",
                  "ownerFullName": "Anita Sharma",
                  "ownerEmail": "%s",
                  "password": "%s"
                }
                """.formatted(legalName, panField, gstinField, stateCode, email, password);
    }

    private static Connection migratorConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl("identity"), "identity_migrator", TEST_PASSWORD);
    }

    private static long count(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static String queryString(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getString(1);
            }
        }
    }
}
