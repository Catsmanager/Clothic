package com.clothic.backend.outfit;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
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
        "clothic.auth.hmac-secret=" + OutfitDeleteApiTest.SECRET,
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=true",
        "spring.datasource.hikari.initialization-fail-timeout=1",
})
class OutfitDeleteApiTest {

    static final String SECRET = "delete-test-only-secret-with-at-least-32-bytes-0123456789";
    static final UUID USER_A = UUID.fromString("d1111111-1111-4111-8111-111111111111");
    static final UUID USER_B = UUID.fromString("d2222222-2222-4222-8222-222222222222");
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final String OUTFIT_A = "da111111-1111-4111-8111-111111111111";
    private static final String OUTFIT_A2 = "da222222-2222-4222-8222-222222222222";
    private static final String OUTFIT_B = "db222222-2222-4222-8222-222222222222";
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
                + " values (?::uuid,?,?::date,'calm','rainy','초기 메모','{top_001}'::text[],'{}'::jsonb,false,'2026-11-12T00:00:00Z')";
        admin.update(sql, OUTFIT_A, USER_A, "2026-11-12");
        admin.update(sql, OUTFIT_A2, USER_A, "2026-11-11");
        admin.update(sql, OUTFIT_B, USER_B, "2026-11-12");
    }

    private static String token(String subject) throws Exception {
        return TestTokens.sign(new MACSigner(SECRET), JWSAlgorithm.HS256, null,
                TestTokens.supabaseClaims().subject(subject).build());
    }

    private HttpResponse<String> delete(String path, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).DELETE();
        if (token != null) request.header("Authorization", "Bearer " + token);
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private HttpResponse<String> remove(String id) throws Exception {
        return delete("/api/outfits/" + id, token(USER_A.toString()));
    }

    private JsonNode list(UUID user) throws Exception {
        return JSON.readTree(TestTokens.get(port, "/api/outfits", token(user.toString())).body());
    }

    private static long rows(String id) {
        return new JdbcTemplate(TestDatabase.superuser())
                .queryForObject("select count(*) from public.outfits where id=?::uuid", Long.class, id);
    }

    @Test
    void deletesOnlyTheOwnedOutfitAndRefetchExcludesIt() throws Exception {
        JsonNode remaining = list(USER_A).get(1);
        var response = remove(OUTFIT_A);
        assertEquals(204, response.statusCode());
        assertTrue(response.body().isEmpty());
        assertEquals(0, rows(OUTFIT_A));
        assertEquals(404, TestTokens.get(port, "/api/outfits/" + OUTFIT_A, token(USER_A.toString())).statusCode());
        JsonNode after = list(USER_A);
        assertEquals(1, after.size());
        assertEquals(remaining, after.get(0));
        assertEquals(1, list(USER_B).size());
    }

    @Test
    void repeatedDeleteIsNotFoundWithoutSideEffects() throws Exception {
        assertEquals(204, remove(OUTFIT_A).statusCode());
        assertEquals(404, remove(OUTFIT_A).statusCode());
        assertEquals(1, rows(OUTFIT_A2));
    }

    @Test
    void otherUsersAndMissingRowsHaveSameNotFoundResultAndStayUnchanged() throws Exception {
        JsonNode before = list(USER_B);
        for (String id : List.of(OUTFIT_B, "ffffffff-ffff-4fff-8fff-ffffffffffff")) {
            var response = remove(id);
            assertEquals(404, response.statusCode());
            assertFalse(response.body().contains("초기 메모"));
            assertFalse(response.body().contains(USER_B.toString()));
        }
        assertEquals(1, rows(OUTFIT_B));
        assertEquals(before, list(USER_B));
    }

    @Test
    void validatesTokensIdsAndOwnerQueriesBeforeDeleting() throws Exception {
        String path = "/api/outfits/" + OUTFIT_A;
        assertEquals(401, delete(path, null).statusCode());
        String forged = TestTokens.sign(new MACSigner("wrong-delete-key-at-least-32-bytes-0123456789"),
                JWSAlgorithm.HS256, null, TestTokens.supabaseClaims().subject(USER_A.toString()).build());
        assertEquals(401, delete(path, forged).statusCode());
        assertEquals(401, delete(path, token("not-a-user")).statusCode());
        for (String id : List.of("not-a-uuid", "1-1-1-1-1")) assertEquals(400, remove(id).statusCode());
        for (String key : List.of("userId", "user_id")) {
            assertEquals(400, delete(path + "?" + key + "=" + USER_B, token(USER_B.toString())).statusCode());
        }
        assertEquals(405, delete("/api/outfits", token(USER_A.toString())).statusCode());
        assertEquals(1, rows(OUTFIT_A));
        assertEquals(2, list(USER_A).size());
    }
}
