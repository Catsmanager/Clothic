package com.clothic.backend.notification;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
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

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "clothic.auth.issuer=" + TestTokens.ISSUER,
        "clothic.auth.hmac-secret=" + NotificationsApiTest.SECRET,
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=true",
        "spring.datasource.hikari.initialization-fail-timeout=1",
})
class NotificationsApiTest {

    static final String SECRET = "notifications-test-only-secret-with-at-least-32-bytes-0123456789";
    static final UUID USER_A = UUID.fromString("e1111111-1111-4111-8111-111111111111");
    static final UUID USER_B = UUID.fromString("e2222222-2222-4222-8222-222222222222");
    static final UUID USER_EMPTY = UUID.fromString("e3333333-3333-4333-8333-333333333333");
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final String NEWEST = "ea111111-1111-4111-8111-111111111111";
    private static final String TIE_LOW = "ea222222-2222-4222-8222-222222222222";
    private static final String TIE_HIGH = "ea333333-3333-4333-8333-333333333333";
    private static final String OLDEST = "ea444444-4444-4444-8444-444444444444";
    private static final String OTHER = "eb111111-1111-4111-8111-111111111111";
    @LocalServerPort private int port;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> TestDatabase.jdbcUrl(TestDatabase.BACKEND_ROLE, TestDatabase.BACKEND_PASSWORD));
        registry.add("spring.datasource.username", () -> TestDatabase.BACKEND_ROLE);
        registry.add("spring.datasource.password", () -> TestDatabase.BACKEND_PASSWORD);
    }

    @BeforeAll
    static void users() {
        TestDatabase.insertUsers(USER_A, USER_B, USER_EMPTY);
    }

    // 다른 테스트가 계정 행을 지울 때 외래 키에 걸리지 않도록 남긴 알림을 정리한다.
    @AfterAll
    static void cleanUp() {
        new JdbcTemplate(TestDatabase.superuser())
                .update("delete from public.notifications where user_id in (?,?,?)", USER_A, USER_B, USER_EMPTY);
    }

    @BeforeEach
    void fixtures() {
        JdbcTemplate admin = new JdbcTemplate(TestDatabase.superuser());
        admin.update("delete from public.notifications where user_id in (?,?,?)", USER_A, USER_B, USER_EMPTY);
        String sql = "insert into public.notifications(id,user_id,type,icon,title,body,read,created_at)"
                + " values (?::uuid,?,?,?,?,?,?,?::timestamptz)";
        // 삽입 순서를 정렬 순서와 다르게 둔다.
        admin.update(sql, OLDEST, USER_A, "system", "info", "오래된", "본문1", true, "2026-11-01T00:00:00Z");
        admin.update(sql, TIE_HIGH, USER_A, "wardrobe", "", "동시각 높음", "본문2", false, "2026-11-10T09:00:00.123456Z");
        admin.update(sql, NEWEST, USER_A, "reminder", "bell", "최신", "본문3", false, "2026-11-12T00:00:00Z");
        admin.update(sql, TIE_LOW, USER_A, "legacy-type", "star", "동시각 낮음", "본문4", false, "2026-11-10T09:00:00.123456Z");
        admin.update(sql, OTHER, USER_B, "reminder", "bell", "남의 알림", "비밀", false, "2026-11-13T00:00:00Z");
    }

    private static String token(UUID subject) throws Exception {
        return token(subject.toString());
    }

    private static String token(String subject) throws Exception {
        return TestTokens.sign(new MACSigner(SECRET), JWSAlgorithm.HS256, null,
                TestTokens.supabaseClaims().subject(subject).build());
    }

    private JsonNode list(UUID user) throws Exception {
        var response = TestTokens.get(port, "/api/notifications", token(user));
        assertEquals(200, response.statusCode());
        return JSON.readTree(response.body());
    }

    @Test
    void returnsOnlyOwnNotificationsNewestFirstWithStableTieOrder() throws Exception {
        JsonNode rows = list(USER_A);
        assertEquals(List.of(NEWEST, TIE_LOW, TIE_HIGH, OLDEST),
                rows.valueStream().map(row -> row.get("id").asString()).toList());
        assertFalse(rows.toString().contains("남의 알림"));
        assertFalse(rows.toString().contains(USER_B.toString()));
    }

    @Test
    void keepsTheAppContractFieldsAndRawValues() throws Exception {
        JsonNode first = list(USER_A).get(0);
        assertEquals(List.of("id", "type", "icon", "title", "body", "read", "createdAt"),
                first.propertyNames().stream().toList());
        assertEquals("reminder", first.get("type").asString());
        assertEquals("bell", first.get("icon").asString());
        assertEquals("최신", first.get("title").asString());
        assertEquals("본문3", first.get("body").asString());
        assertFalse(first.get("read").asBoolean());
        JsonNode tie = list(USER_A).get(2);
        // 앱이 판단할 값(알 수 없는 type, 빈 아이콘)과 마이크로초 시각을 서버가 바꾸지 않는다.
        assertEquals("", tie.get("icon").asString());
        assertEquals("legacy-type", list(USER_A).get(1).get("type").asString());
        assertTrue(tie.get("createdAt").asString().contains(".123456"));
        assertTrue(list(USER_A).get(3).get("read").asBoolean());
    }

    @Test
    void emptyResultIsAnEmptyArray() throws Exception {
        assertEquals("[]", TestTokens.get(port, "/api/notifications", token(USER_EMPTY)).body());
    }

    @Test
    void rejectsInvalidTokensAndUserParameters() throws Exception {
        assertEquals(401, TestTokens.get(port, "/api/notifications", null).statusCode());
        String forged = TestTokens.sign(new MACSigner("wrong-notification-key-at-least-32-bytes-0123456789"),
                JWSAlgorithm.HS256, null, TestTokens.supabaseClaims().subject(USER_A.toString()).build());
        assertEquals(401, TestTokens.get(port, "/api/notifications", forged).statusCode());
        assertEquals(401, TestTokens.get(port, "/api/notifications", token("not-a-user")).statusCode());
        for (String key : List.of("userId", "user_id")) {
            var response = TestTokens.get(port, "/api/notifications?" + key + "=" + USER_B, token(USER_A));
            assertEquals(400, response.statusCode());
            assertFalse(response.body().contains("남의 알림"));
        }
    }
}
