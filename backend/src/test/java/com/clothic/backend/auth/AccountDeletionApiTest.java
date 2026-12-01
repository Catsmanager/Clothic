package com.clothic.backend.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.clothic.backend.item.TestDatabase;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACSigner;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** 자체 인증(S-02) 계정 삭제(F-18)를 서버 소유 스키마에서 실제 HTTP로 확인한다. */
@EnabledIfSystemProperty(named = "clothic.test.schema", matches = "owned")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "clothic.auth.local.signing-secret=" + AccountDeletionApiTest.SECRET,
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=true",
        "spring.datasource.hikari.initialization-fail-timeout=1",
})
class AccountDeletionApiTest {

    static final String SECRET = "account-deletion-test-only-signing-secret-with-at-least-32-bytes-01";
    private static final String PASSWORD = "correct horse 1";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final List<String> USER_TABLES = List.of("items", "outfits", "notifications", "refresh_tokens");

    @DynamicPropertySource
    static void backendConnection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> TestDatabase.jdbcUrl(TestDatabase.BACKEND_ROLE, TestDatabase.BACKEND_PASSWORD));
        registry.add("spring.datasource.username", () -> TestDatabase.BACKEND_ROLE);
        registry.add("spring.datasource.password", () -> TestDatabase.BACKEND_PASSWORD);
    }

    @LocalServerPort private int port;
    private final JdbcTemplate admin = new JdbcTemplate(TestDatabase.superuser());

    private HttpResponse<String> send(String method, String path, String body, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (body != null) request.header("Content-Type", "application/json");
        if (token != null) request.header("Authorization", "Bearer " + token);
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private static String credentials(String email) {
        return JSON.createObjectNode().put("email", email).put("password", PASSWORD).toString();
    }

    private JsonNode signup(String email) throws Exception {
        var response = send("POST", "/api/auth/signup", credentials(email), null);
        assertEquals(201, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    /** 계정 하나와 그 사용자의 아이템·코디·알림을 만든다. */
    private JsonNode accountWithData() throws Exception {
        JsonNode account = signup("delete-" + UUID.randomUUID() + "@test.local");
        UUID userId = UUID.fromString(account.get("userId").asString());
        admin.update("insert into public.items (user_id,name,category,color) values (?,'옷','top','#000000')", userId);
        admin.update("insert into public.outfits (user_id,date,item_ids,item_colors) values (?,'2026-11-12','{top_001}','{}')", userId);
        admin.update("insert into public.notifications (user_id,type,icon,title,body) values (?,'system','info','t','b')", userId);
        return account;
    }

    private Map<String, Integer> rows(UUID userId) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("users", admin.queryForObject("select count(*) from public.users where id=?", Integer.class, userId));
        counts.put("profiles", admin.queryForObject("select count(*) from public.profiles where id=?", Integer.class, userId));
        for (String table : USER_TABLES) {
            counts.put(table, admin.queryForObject("select count(*) from public." + table + " where user_id=?", Integer.class, userId));
        }
        return counts;
    }

    private static UUID id(JsonNode account) {
        return UUID.fromString(account.get("userId").asString());
    }

    @Test
    void deletesTheCallersAccountAndAllDataButKeepsOtherUsers() throws Exception {
        JsonNode mine = accountWithData();
        JsonNode other = accountWithData();
        Map<String, Integer> otherBefore = rows(id(other));
        assertEquals(1, rows(id(mine)).get("refresh_tokens"));

        var response = send("DELETE", "/api/account", null, mine.get("accessToken").asString());
        assertEquals(204, response.statusCode(), response.body());
        assertTrue(response.body().isEmpty());
        assertTrue(rows(id(mine)).values().stream().allMatch(count -> count == 0), rows(id(mine)).toString());
        assertEquals(otherBefore, rows(id(other)));
        assertEquals(200, TestTokens.get(port, "/api/profile", other.get("accessToken").asString()).statusCode());
    }

    @Test
    void sessionEndsAndTheEmailCanStartFresh() throws Exception {
        JsonNode mine = accountWithData();
        String email = mine.get("email").asString(), token = mine.get("accessToken").asString();
        String refresh = JSON.createObjectNode().put("refreshToken", mine.get("refreshToken").asString()).toString();
        assertEquals(204, send("DELETE", "/api/account", null, token).statusCode());

        assertEquals(401, send("POST", "/api/auth/login", credentials(email), null).statusCode());
        assertEquals(401, send("POST", "/api/auth/refresh", refresh, null).statusCode());
        // 남은 접근 토큰으로 다시 지우거나 프로필을 읽으면 없는 계정이다.
        assertEquals(404, send("DELETE", "/api/account", null, token).statusCode());
        assertEquals(404, TestTokens.get(port, "/api/profile", token).statusCode());
        assertEquals("[]", TestTokens.get(port, "/api/items", token).body());

        JsonNode fresh = signup(email);
        assertNotEquals(id(mine), id(fresh));
        assertEquals(0, rows(id(fresh)).get("items"));
    }

    @Test
    void rejectsMissingForgedTokensAndUserParametersWithoutDeleting() throws Exception {
        JsonNode mine = accountWithData();
        JsonNode other = accountWithData();
        Map<String, Integer> mineBefore = rows(id(mine)), otherBefore = rows(id(other));

        assertEquals(401, send("DELETE", "/api/account", null, null).statusCode());
        String forged = TestTokens.sign(new MACSigner("wrong-account-key-at-least-32-bytes-0123456789"),
                JWSAlgorithm.HS256, null, TestTokens.supabaseClaims().subject(id(mine).toString()).build());
        assertEquals(401, send("DELETE", "/api/account", null, forged).statusCode());
        for (String key : List.of("userId", "user_id")) {
            var response = send("DELETE", "/api/account?" + key + "=" + id(other), null,
                    mine.get("accessToken").asString());
            assertEquals(400, response.statusCode());
        }
        assertEquals(mineBefore, rows(id(mine)));
        assertEquals(otherBefore, rows(id(other)));
    }
}
