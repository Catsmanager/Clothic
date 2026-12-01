package com.clothic.backend.outfit;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
        "clothic.auth.hmac-secret=" + OutfitFavoriteApiTest.SECRET,
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=true",
        "spring.datasource.hikari.initialization-fail-timeout=1",
})
class OutfitFavoriteApiTest {

    static final String SECRET = "favorite-test-only-secret-with-at-least-32-bytes-0123456789";
    static final UUID USER_A = UUID.fromString("c1111111-1111-4111-8111-111111111111");
    static final UUID USER_B = UUID.fromString("c2222222-2222-4222-8222-222222222222");
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final String OUTFIT_A = "ca111111-1111-4111-8111-111111111111";
    private static final String OUTFIT_B = "cb222222-2222-4222-8222-222222222222";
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

    @BeforeEach
    void clearFixtures() {
        JdbcTemplate admin = new JdbcTemplate(TestDatabase.superuser());
        admin.update("delete from public.outfits where user_id in (?,?)", USER_A, USER_B);
        String sql = "insert into public.outfits(id,user_id,date,mood,weather,memo,item_ids,item_colors,is_favorite,created_at)"
                + " values (?::uuid,?,'2026-11-12','calm','rainy','초기 메모',?::text[],?::jsonb,false,'2026-11-12T00:00:00Z')";
        admin.update(sql, OUTFIT_A, USER_A, "{top_001,deleted-legacy-id}", "{\"top_001\":\"#ABCDEF\"}");
        admin.update(sql, OUTFIT_B, USER_B, "{top_002}", "{}");
    }

    private static String token(String subject) throws Exception {
        return TestTokens.sign(new MACSigner(SECRET), JWSAlgorithm.HS256, null,
                TestTokens.supabaseClaims().subject(subject).build());
    }

    private HttpResponse<String> patch(String path, String body, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private HttpResponse<String> favorite(String id, String body) throws Exception {
        return patch("/api/outfits/" + id + "/favorite", body, token(USER_A.toString()));
    }

    private JsonNode get(String id, UUID user) throws Exception {
        return JSON.readTree(TestTokens.get(port, "/api/outfits/" + id, token(user.toString())).body());
    }

    @Test
    void togglesFavoriteAndPreservesEveryOtherField() throws Exception {
        JsonNode before = get(OUTFIT_A, USER_A);
        var on = favorite(OUTFIT_A, "{\"isFavorite\":true}");
        assertEquals(200, on.statusCode());
        JsonNode after = JSON.readTree(on.body());
        assertTrue(after.get("isFavorite").asBoolean());
        for (String key : List.of("id", "userId", "date", "mood", "weather", "memo", "itemIds", "itemColors", "createdAt")) {
            assertEquals(before.get(key), after.get(key), key);
        }
        assertEquals(after, get(OUTFIT_A, USER_A));
        assertEquals(after, JSON.readTree(TestTokens.get(port, "/api/outfits", token(USER_A.toString())).body()).get(0));

        // 같은 값을 다시 보내도 성공한다(빠른 연속 입력의 중복 요청).
        assertEquals(after, JSON.readTree(favorite(OUTFIT_A, "{\"isFavorite\":true}").body()));
        var off = favorite(OUTFIT_A, "{\"isFavorite\":false}");
        assertEquals(200, off.statusCode());
        assertFalse(JSON.readTree(off.body()).get("isFavorite").asBoolean());
        assertFalse(get(OUTFIT_A, USER_A).get("isFavorite").asBoolean());
    }

    @Test
    void rapidSequentialChangesLeaveTheLastValue() throws Exception {
        boolean value = false;
        for (int i = 0; i < 7; i++) {
            value = !value;
            assertEquals(200, favorite(OUTFIT_A, "{\"isFavorite\":" + value + "}").statusCode());
        }
        assertEquals(value, get(OUTFIT_A, USER_A).get("isFavorite").asBoolean());
    }

    @Test
    void otherUsersAndMissingRowsHaveSameNotFoundResultAndStayUnchanged() throws Exception {
        JsonNode before = get(OUTFIT_B, USER_B);
        for (String id : List.of(OUTFIT_B, "ffffffff-ffff-4fff-8fff-ffffffffffff")) {
            var response = favorite(id, "{\"isFavorite\":true}");
            assertEquals(404, response.statusCode());
            assertFalse(response.body().contains("초기 메모"));
            assertFalse(response.body().contains(USER_B.toString()));
        }
        assertEquals(before, get(OUTFIT_B, USER_B));
    }

    @Test
    void acceptsOnlyOneBooleanFieldWithoutWriting() throws Exception {
        JsonNode before = get(OUTFIT_A, USER_A);
        for (String body : List.of("{}", "null", "[]", "not-json", "true", "{\"isFavorite\":null}",
                "{\"isFavorite\":\"true\"}", "{\"isFavorite\":1}", "{\"is_favorite\":true}", "{\"favorite\":true}")) {
            assertEquals(400, favorite(OUTFIT_A, body).statusCode(), body);
        }
        for (String key : List.of("id", "userId", "user_id", "date", "mood", "memo", "itemIds", "createdAt", "extra")) {
            assertEquals(400, favorite(OUTFIT_A, JSON.writeValueAsString(Map.of("isFavorite", true, key, "forged")))
                    .statusCode(), key);
        }
        assertEquals(before, get(OUTFIT_A, USER_A));
    }

    @Test
    void validatesTokensIdsAndOwnerQueriesBeforeUpdating() throws Exception {
        String body = "{\"isFavorite\":true}", path = "/api/outfits/" + OUTFIT_A + "/favorite";
        assertEquals(401, patch(path, body, null).statusCode());
        String forged = TestTokens.sign(new MACSigner("wrong-favorite-key-at-least-32-bytes-0123456789"),
                JWSAlgorithm.HS256, null, TestTokens.supabaseClaims().subject(USER_A.toString()).build());
        assertEquals(401, patch(path, body, forged).statusCode());
        assertEquals(401, patch(path, body, token("not-a-user")).statusCode());
        for (String id : List.of("not-a-uuid", "1-1-1-1-1")) assertEquals(400, favorite(id, body).statusCode());
        for (String key : List.of("userId", "user_id")) {
            assertEquals(400, patch(path + "?" + key + "=" + USER_B, body, token(USER_A.toString())).statusCode());
        }
        assertFalse(get(OUTFIT_A, USER_A).get("isFavorite").asBoolean());
    }
}
