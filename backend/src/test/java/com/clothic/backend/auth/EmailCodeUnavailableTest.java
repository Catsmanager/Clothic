package com.clothic.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.clothic.backend.item.TestDatabase;

/** 메일 코드(S-04 재설정·S-10 가입 확인)를 쓸 수 없는 설정: 메일 발송 미설정은 503, 자체 인증 꺼짐은 공개 경로가 아니다(401). */
class EmailCodeUnavailableTest {

    private static void backendConnection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> TestDatabase.jdbcUrl(TestDatabase.BACKEND_ROLE, TestDatabase.BACKEND_PASSWORD));
        registry.add("spring.datasource.username", () -> TestDatabase.BACKEND_ROLE);
        registry.add("spring.datasource.password", () -> TestDatabase.BACKEND_PASSWORD);
    }

    private static int post(int port, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode();
        }
    }

    private static String email() {
        return "{\"email\":\"reset-" + UUID.randomUUID() + "@test.local\"}";
    }

    /** 메일 서버 호스트·보내는 주소가 없으면(기본 설정) 코드를 보내야 하는 요청은 가입 여부와 관계없이 503이고 계정을 만들지 않는다. */
    @Nested
    @EnabledIfSystemProperty(named = "clothic.test.schema", matches = "owned")
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
            "clothic.auth.local.signing-secret=" + AuthApiTest.SECRET,
            "spring.datasource.hikari.initialization-fail-timeout=1",
    })
    class WithoutMail {
        @LocalServerPort private int port;

        @DynamicPropertySource
        static void connection(DynamicPropertyRegistry registry) {
            backendConnection(registry);
        }

        @Test
        void codeRequestsAreUnavailable() throws Exception {
            String email = "nomail-" + UUID.randomUUID() + "@test.local";
            assertEquals(503, post(port, "/api/auth/signup",
                    "{\"email\":\"" + email + "\",\"password\":\"long enough 1\"}"));
            assertEquals(0, new JdbcTemplate(TestDatabase.superuser())
                    .queryForObject("select count(*) from public.users where email = ?", Integer.class, email));
            assertEquals(503, post(port, "/api/auth/password-reset/request", email()));
            assertEquals(503, post(port, "/api/auth/verify-email/request", email()));
        }
    }

    /** Supabase 토큰 설정에서는 재설정·확인 경로가 공개되지 않아 토큰 없는 요청은 가입·로그인과 같이 401이다. */
    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
            "clothic.auth.issuer=" + TestTokens.ISSUER,
            "clothic.auth.hmac-secret=" + AccountDeletionUnavailableTest.SECRET,
            "spring.datasource.hikari.initialization-fail-timeout=1",
            "spring.mail.host=127.0.0.1",
            "clothic.auth.email-code.from=noreply@clothic.test",
    })
    class WithoutLocalAuth {
        @LocalServerPort private int port;

        @DynamicPropertySource
        static void connection(DynamicPropertyRegistry registry) {
            backendConnection(registry);
        }

        @Test
        void routesAreNotPublic() throws Exception {
            assertEquals(401, post(port, "/api/auth/password-reset/request", email()));
            assertEquals(401, post(port, "/api/auth/password-reset/confirm",
                    "{\"email\":\"a@test.local\",\"code\":\"123456\",\"newPassword\":\"long enough 1\"}"));
            assertEquals(401, post(port, "/api/auth/verify-email/request", email()));
            assertEquals(401, post(port, "/api/auth/verify-email/confirm",
                    "{\"email\":\"a@test.local\",\"password\":\"long enough 1\",\"code\":\"123456\"}"));
        }
    }
}
