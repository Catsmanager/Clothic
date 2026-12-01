package com.clothic.backend.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.clothic.backend.item.TestDatabase;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACSigner;

/** Supabase 토큰 설정(자체 인증 꺼짐)에서는 계정 삭제 경로가 없고 아무것도 지우지 않는다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "clothic.auth.issuer=" + TestTokens.ISSUER,
        "clothic.auth.hmac-secret=" + AccountDeletionUnavailableTest.SECRET,
        "spring.datasource.hikari.initialization-fail-timeout=1",
})
class AccountDeletionUnavailableTest {
    static final String SECRET = "account-unavailable-test-only-secret-with-at-least-32-bytes-01";
    static final UUID USER = UUID.fromString("a7777777-7777-4777-8777-777777777777");
    @LocalServerPort private int port;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> TestDatabase.jdbcUrl(TestDatabase.BACKEND_ROLE, TestDatabase.BACKEND_PASSWORD));
        registry.add("spring.datasource.username", () -> TestDatabase.BACKEND_ROLE);
        registry.add("spring.datasource.password", () -> TestDatabase.BACKEND_PASSWORD);
    }

    @Test
    void returnsNotFoundAndKeepsTheUser() throws Exception {
        TestDatabase.insertUsers(USER);
        String token = TestTokens.sign(new MACSigner(SECRET), JWSAlgorithm.HS256, null,
                TestTokens.supabaseClaims().subject(USER.toString()).build());
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/account"))
                    .header("Authorization", "Bearer " + token).DELETE().build();
            assertEquals(404, client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
        }
        assertEquals(200, TestTokens.get(port, "/api/profile", token).statusCode());
        TestDatabase.deleteUsers(USER);
    }
}
