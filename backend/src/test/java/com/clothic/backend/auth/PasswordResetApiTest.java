package com.clothic.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.clothic.backend.item.TestDatabase;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 비밀번호 재설정(S-04)을 서버 소유 스키마·실제 HTTP·테스트용 SMTP 서버로 확인한다. 메일은 운영과 같은 SMTP 경로로 나간다.
 * 각 테스트는 고유한 이메일을 써서 서로 영향을 주지 않는다.
 */
@EnabledIfSystemProperty(named = "clothic.test.schema", matches = "owned")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "clothic.auth.local.signing-secret=" + AuthApiTest.SECRET,
        "spring.datasource.hikari.initialization-fail-timeout=1",
})
class PasswordResetApiTest {

    private static final String PASSWORD = "correct horse 1";
    private static final String NEW_PASSWORD = "battery staple 2";
    private static final ObjectMapper JSON = new ObjectMapper();

    @DynamicPropertySource
    static void connections(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> TestDatabase.jdbcUrl(TestDatabase.BACKEND_ROLE, TestDatabase.BACKEND_PASSWORD));
        registry.add("spring.datasource.username", () -> TestDatabase.BACKEND_ROLE);
        registry.add("spring.datasource.password", () -> TestDatabase.BACKEND_PASSWORD);
        TestMail.register(registry);
    }

    @LocalServerPort
    private int port;

    private final JdbcTemplate admin = new JdbcTemplate(TestDatabase.superuser());

    private static String newEmail() {
        return "reset-" + UUID.randomUUID() + "@test.local";
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return TestMail.post(port, path, body);
    }

    private static String credentials(String email, String password) {
        return JSON.createObjectNode().put("email", email).put("password", password).toString();
    }

    private static String confirmBody(String email, String code, String newPassword) {
        return JSON.createObjectNode().put("email", email).put("code", code).put("newPassword", newPassword).toString();
    }

    /** 가입하고 이메일 확인까지 마친 토큰 응답(S-10). */
    private JsonNode signup(String email) throws Exception {
        return TestMail.signupVerified(port, email, PASSWORD);
    }

    private int requestReset(String email) throws Exception {
        return post("/api/auth/password-reset/request", JSON.createObjectNode().put("email", email).toString())
                .statusCode();
    }

    private int confirm(String email, String code, String newPassword) throws Exception {
        return post("/api/auth/password-reset/confirm", confirmBody(email, code, newPassword)).statusCode();
    }

    private int login(String email, String password) throws Exception {
        return post("/api/auth/login", credentials(email, password)).statusCode();
    }

    private static List<MimeMessage> mailTo(String email) throws Exception {
        return TestMail.to(email, TestMail.RESET_SUBJECT);
    }

    private static String awaitCode(String email, int count) throws Exception {
        return TestMail.awaitCode(email, TestMail.RESET_SUBJECT, count);
    }

    private static String wrong(String code) {
        return TestMail.wrong(code);
    }

    @Test
    void resetOnAnUnverifiedAccountAlsoVerifiesTheEmail() throws Exception {
        String email = newEmail();
        assertEquals(202, post("/api/auth/signup", credentials(email, PASSWORD)).statusCode());
        assertEquals(403, login(email, PASSWORD), "확인 전에는 로그인할 수 없다");

        assertEquals(202, requestReset(email));
        assertEquals(204, confirm(email, awaitCode(email, 1), NEW_PASSWORD));
        assertEquals(200, login(email, NEW_PASSWORD), "재설정 코드도 메일 소유를 확인한다");
    }

    @Test
    void resetCodeChangesPasswordAndEndsExistingSessions() throws Exception {
        String email = newEmail();
        JsonNode session = signup(email);

        assertEquals(202, requestReset(email));
        String code = awaitCode(email, 1);

        assertEquals(400, confirm(email, wrong(code), NEW_PASSWORD), "틀린 코드는 거부한다");
        assertEquals(200, login(email, PASSWORD), "틀린 코드로는 비밀번호가 바뀌지 않는다");

        assertEquals(204, confirm(email, code, NEW_PASSWORD));
        assertEquals(401, login(email, PASSWORD), "이전 비밀번호는 더 이상 쓸 수 없다");
        assertEquals(200, login(email, NEW_PASSWORD));
        assertEquals(401, post("/api/auth/refresh", JSON.createObjectNode()
                .put("refreshToken", session.get("refreshToken").asString()).toString()).statusCode(),
                "재설정 전에 발급된 갱신 토큰은 모두 폐기된다");
        assertEquals(400, confirm(email, code, "another pass 3"), "한 번 쓴 코드는 다시 쓸 수 없다");
        assertEquals(200, login(email, NEW_PASSWORD));
    }

    @Test
    void requestDoesNotRevealWhetherAnAccountExists() throws Exception {
        String unknown = newEmail();
        HttpResponse<String> known = post("/api/auth/password-reset/request",
                JSON.createObjectNode().put("email", signup(newEmail()).get("email").asString()).toString());
        HttpResponse<String> missing = post("/api/auth/password-reset/request",
                JSON.createObjectNode().put("email", unknown).toString());

        assertEquals(202, known.statusCode());
        assertEquals(known.statusCode(), missing.statusCode());
        assertEquals(known.body(), missing.body());
        assertEquals(400, confirm(unknown, "123456", NEW_PASSWORD), "없는 계정은 틀린 코드와 같게 거부한다");
        Thread.sleep(300);
        assertEquals(0, mailTo(unknown).size(), "없는 계정에는 메일을 보내지 않는다");
    }

    @Test
    void emailIsNormalizedLikeLogin() throws Exception {
        String email = newEmail();
        signup(email);

        assertEquals(202, requestReset("  " + email.toUpperCase() + " "));
        String code = awaitCode(email, 1);
        assertEquals(204, confirm(email.toUpperCase(), code, NEW_PASSWORD));
        assertEquals(200, login(email, NEW_PASSWORD));
    }

    @Test
    void codeStopsWorkingAfterTooManyAttempts() throws Exception {
        String email = newEmail();
        signup(email);
        assertEquals(202, requestReset(email));
        String code = awaitCode(email, 1);

        for (int i = 0; i < 4; i++) {
            assertEquals(400, confirm(email, wrong(code), NEW_PASSWORD));
        }
        assertEquals(400, confirm(email, "not-a-code", NEW_PASSWORD), "형식이 틀린 코드도 시도 횟수에 들어간다");
        assertEquals(400, confirm(email, code, NEW_PASSWORD), "다섯 번 틀린 뒤에는 맞는 코드도 받지 않는다");
        assertEquals(200, login(email, PASSWORD));
    }

    @Test
    void expiredCodeIsRejected() throws Exception {
        String email = newEmail();
        String userId = signup(email).get("userId").asString();
        assertEquals(202, requestReset(email));
        String code = awaitCode(email, 1);

        admin.update("update public.email_codes set expires_at = now() - interval '1 second' where user_id = ?",
                UUID.fromString(userId));
        assertEquals(400, confirm(email, code, NEW_PASSWORD));
        assertEquals(200, login(email, PASSWORD));
    }

    @Test
    void repeatedRequestsAreThrottledAndANewCodeReplacesTheOldOne() throws Exception {
        String email = newEmail();
        String userId = signup(email).get("userId").asString();
        assertEquals(202, requestReset(email));
        String first = awaitCode(email, 1);

        assertEquals(202, requestReset(email));
        Thread.sleep(300);
        assertEquals(1, mailTo(email).size(), "짧은 시간 안의 재요청은 메일을 다시 보내지 않는다");

        admin.update("update public.email_codes set created_at = now() - interval '2 minutes' where user_id = ?",
                UUID.fromString(userId));
        assertEquals(202, requestReset(email));
        String second = awaitCode(email, 2);

        if (!first.equals(second)) {
            assertEquals(400, confirm(email, first, NEW_PASSWORD), "새 코드를 받으면 이전 코드는 쓸 수 없다");
        }
        assertEquals(204, confirm(email, second, NEW_PASSWORD));
        assertEquals(200, login(email, NEW_PASSWORD));
    }

    @Test
    void oneUsersCodeCannotResetAnotherAccount() throws Exception {
        String alice = newEmail();
        String bob = newEmail();
        signup(alice);
        signup(bob);
        assertEquals(202, requestReset(bob));
        String bobCode = awaitCode(bob, 1);

        assertEquals(400, confirm(alice, bobCode, NEW_PASSWORD));
        assertEquals(200, login(alice, PASSWORD));
        assertEquals(200, login(bob, PASSWORD));
    }

    @Test
    void concurrentConfirmationsUseTheCodeOnlyOnce() throws Exception {
        String email = newEmail();
        signup(email);
        assertEquals(202, requestReset(email));
        String code = awaitCode(email, 1);

        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String password = NEW_PASSWORD + i;
            calls.add(() -> confirm(email, code, password));
        }
        ExecutorService pool = Executors.newFixedThreadPool(calls.size());
        List<Integer> statuses = new ArrayList<>();
        try {
            for (Future<Integer> result : pool.invokeAll(calls)) {
                statuses.add(result.get());
            }
        } finally {
            pool.shutdown();
        }
        assertEquals(1, statuses.stream().filter(status -> status == 204).count(), statuses.toString());
        assertEquals(3, statuses.stream().filter(status -> status == 400).count(), statuses.toString());
    }

    @Test
    void malformedRequestsAreRejectedWithoutChangingAnything() throws Exception {
        String email = newEmail();
        signup(email);

        assertEquals(400, post("/api/auth/password-reset/request", "{}").statusCode());
        assertEquals(400, post("/api/auth/password-reset/request",
                JSON.createObjectNode().put("email", email).put("userId", UUID.randomUUID().toString()).toString())
                .statusCode(), "허용하지 않은 키는 거부한다");
        assertEquals(400, requestReset("not-an-email"));
        assertEquals(400, confirm(email, "123456", "short"), "새 비밀번호는 가입과 같은 규칙을 따른다");
        assertEquals(400, confirm(email, "123456", "가".repeat(30)));
        assertEquals(400, post("/api/auth/password-reset/confirm",
                JSON.createObjectNode().put("email", email).put("code", 123456).put("newPassword", NEW_PASSWORD)
                        .toString()).statusCode(), "코드는 문자열이어야 한다");
        assertEquals(200, login(email, PASSWORD));
    }
}
