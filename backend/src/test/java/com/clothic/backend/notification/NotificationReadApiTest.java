package com.clothic.backend.notification;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.clothic.backend.auth.TestTokens;
import com.clothic.backend.item.TestDatabase;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACSigner;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "clothic.auth.issuer=" + TestTokens.ISSUER,
        "clothic.auth.hmac-secret=" + NotificationReadApiTest.SECRET,
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=true",
        "spring.datasource.hikari.initialization-fail-timeout=1",
})
class NotificationReadApiTest {

    static final String SECRET = "notification-read-test-only-secret-with-at-least-32-bytes-0123";
    static final UUID USER_A = UUID.fromString("f1111111-1111-4111-8111-111111111111");
    static final UUID USER_B = UUID.fromString("f2222222-2222-4222-8222-222222222222");

    private static final String A_UNREAD = "fa111111-1111-4111-8111-111111111111";
    private static final String A_UNREAD2 = "fa222222-2222-4222-8222-222222222222";
    private static final String A_READ = "fa333333-3333-4333-8333-333333333333";
    private static final String B_UNREAD = "fb111111-1111-4111-8111-111111111111";
    @LocalServerPort private int port;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> TestDatabase.jdbcUrl(TestDatabase.BACKEND_ROLE, TestDatabase.BACKEND_PASSWORD));
        registry.add("spring.datasource.username", () -> TestDatabase.BACKEND_ROLE);
        registry.add("spring.datasource.password", () -> TestDatabase.BACKEND_PASSWORD);
    }

    @BeforeAll
    static void users() {
        TestDatabase.insertUsers(USER_A, USER_B);
    }

    // 다른 테스트가 계정 행을 지울 때 외래 키에 걸리지 않도록 남긴 알림을 정리한다.
    @AfterAll
    static void cleanUp() {
        new JdbcTemplate(TestDatabase.superuser())
                .update("delete from public.notifications where user_id in (?,?)", USER_A, USER_B);
    }

    @BeforeEach
    void fixtures() {
        JdbcTemplate admin = new JdbcTemplate(TestDatabase.superuser());
        admin.update("delete from public.notifications where user_id in (?,?)", USER_A, USER_B);
        String sql = "insert into public.notifications(id,user_id,type,icon,title,body,read,created_at)"
                + " values (?::uuid,?,'reminder','bell','제목','본문',?,'2026-11-12T00:00:00Z')";
        admin.update(sql, A_UNREAD, USER_A, false);
        admin.update(sql, A_UNREAD2, USER_A, false);
        admin.update(sql, A_READ, USER_A, true);
        admin.update(sql, B_UNREAD, USER_B, false);
    }

    private static String token(String subject) throws Exception {
        return TestTokens.sign(new MACSigner(SECRET), JWSAlgorithm.HS256, null,
                TestTokens.supabaseClaims().subject(subject).build());
    }

    private HttpResponse<String> post(String path, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).POST(HttpRequest.BodyPublishers.noBody());
        if (token != null) request.header("Authorization", "Bearer " + token);
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private HttpResponse<String> asA(String path) throws Exception {
        return post(path, token(USER_A.toString()));
    }

    private static Map<String, Boolean> readState() {
        Map<String, Boolean> state = new java.util.TreeMap<>();
        new JdbcTemplate(TestDatabase.superuser()).query(
                "select id::text, read from public.notifications where user_id in (?,?)",
                row -> { state.put(row.getString(1), row.getBoolean(2)); }, USER_A, USER_B);
        return state;
    }

    @Test
    void marksOnlyTheOwnedNotificationAndIsIdempotent() throws Exception {
        var response = asA("/api/notifications/" + A_UNREAD + "/read");
        assertEquals(204, response.statusCode());
        assertTrue(response.body().isEmpty());
        assertEquals(Map.of(A_UNREAD, true, A_UNREAD2, false, A_READ, true, B_UNREAD, false), readState());
        assertEquals(204, asA("/api/notifications/" + A_UNREAD + "/read").statusCode());
        assertEquals(204, asA("/api/notifications/" + A_READ + "/read").statusCode());
        // 목록 조회에도 반영된다.
        var list = TestTokens.get(port, "/api/notifications", token(USER_A.toString())).body();
        assertTrue(list.contains("\"id\":\"" + A_UNREAD + "\""));
        assertEquals(Map.of(A_UNREAD, true, A_UNREAD2, false, A_READ, true, B_UNREAD, false), readState());
    }

    @Test
    void otherUsersAndMissingNotificationsHaveSameNotFoundResultAndStayUnchanged() throws Exception {
        Map<String, Boolean> before = readState();
        for (String id : List.of(B_UNREAD, "ffffffff-ffff-4fff-8fff-ffffffffffff")) {
            var response = asA("/api/notifications/" + id + "/read");
            assertEquals(404, response.statusCode());
            assertFalse(response.body().contains(USER_B.toString()));
        }
        assertEquals(before, readState());
    }

    @Test
    void readAllChangesOnlyTheCallersUnreadNotifications() throws Exception {
        var response = asA("/api/notifications/read-all");
        assertEquals(204, response.statusCode());
        assertEquals(Map.of(A_UNREAD, true, A_UNREAD2, true, A_READ, true, B_UNREAD, false), readState());
        assertEquals(204, asA("/api/notifications/read-all").statusCode());
        assertEquals(204, post("/api/notifications/read-all", token(USER_B.toString())).statusCode());
        assertEquals(Map.of(A_UNREAD, true, A_UNREAD2, true, A_READ, true, B_UNREAD, true), readState());
    }

    @Test
    void validatesTokensIdsAndOwnerQueriesBeforeWriting() throws Exception {
        Map<String, Boolean> before = readState();
        String one = "/api/notifications/" + A_UNREAD + "/read", all = "/api/notifications/read-all";
        for (String path : List.of(one, all)) {
            assertEquals(401, post(path, null).statusCode());
            String forged = TestTokens.sign(new MACSigner("wrong-read-key-at-least-32-bytes-0123456789"),
                    JWSAlgorithm.HS256, null, TestTokens.supabaseClaims().subject(USER_A.toString()).build());
            assertEquals(401, post(path, forged).statusCode());
            assertEquals(401, post(path, token("not-a-user")).statusCode());
            for (String key : List.of("userId", "user_id")) {
                assertEquals(400, asA(path + "?" + key + "=" + USER_B).statusCode());
            }
        }
        for (String id : List.of("not-a-uuid", "1-1-1-1-1")) {
            assertEquals(400, asA("/api/notifications/" + id + "/read").statusCode());
        }
        assertEquals(before, readState());
    }
}
