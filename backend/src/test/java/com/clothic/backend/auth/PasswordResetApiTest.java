package com.clothic.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.clothic.backend.item.TestDatabase;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetupTest;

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
        "spring.mail.host=127.0.0.1",
        "spring.mail.properties.mail.smtp.auth=false",
        "spring.mail.properties.mail.smtp.starttls.enable=false",
        "spring.mail.properties.mail.smtp.starttls.required=false",
        "clothic.auth.password-reset.from=noreply@clothic.test",
})
class PasswordResetApiTest {

    private static final String PASSWORD = "correct horse 1";
    private static final String NEW_PASSWORD = "battery staple 2";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern CODE = Pattern.compile("(?m)^\\s*([0-9]{6})\\s*$");
    private static final GreenMail SMTP = new GreenMail(ServerSetupTest.SMTP.dynamicPort());

    static {
        SMTP.start();
    }

    @AfterAll
    static void stopSmtp() {
        SMTP.stop();
    }

    @DynamicPropertySource
    static void connections(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> TestDatabase.jdbcUrl(TestDatabase.BACKEND_ROLE, TestDatabase.BACKEND_PASSWORD));
        registry.add("spring.datasource.username", () -> TestDatabase.BACKEND_ROLE);
        registry.add("spring.datasource.password", () -> TestDatabase.BACKEND_PASSWORD);
        registry.add("spring.mail.port", () -> SMTP.getSmtp().getPort());
    }

    @LocalServerPort
    private int port;

    private final JdbcTemplate admin = new JdbcTemplate(TestDatabase.superuser());

    private static String newEmail() {
        return "reset-" + UUID.randomUUID() + "@test.local";
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static String credentials(String email, String password) {
        return JSON.createObjectNode().put("email", email).put("password", password).toString();
    }

    private static String confirmBody(String email, String code, String newPassword) {
        return JSON.createObjectNode().put("email", email).put("code", code).put("newPassword", newPassword).toString();
    }

    private JsonNode signup(String email) throws Exception {
        HttpResponse<String> response = post("/api/auth/signup", credentials(email, PASSWORD));
        assertEquals(201, response.statusCode(), response.body());
        return JSON.readTree(response.body());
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
        List<MimeMessage> found = new ArrayList<>();
        for (MimeMessage message : SMTP.getReceivedMessages()) {
            if (message.getRecipients(Message.RecipientType.TO)[0].toString().equals(email)) {
                found.add(message);
            }
        }
        return found;
    }

    /** 발송은 요청과 분리되어 있으므로 도착을 기다린다. count번째 메일의 코드를 돌려준다. */
    private static String awaitCode(String email, int count) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (System.nanoTime() < deadline) {
            List<MimeMessage> messages = mailTo(email);
            if (messages.size() >= count) {
                MimeMessage message = messages.get(count - 1);
                assertEquals("noreply@clothic.test", message.getFrom()[0].toString());
                assertEquals("[Clothic] 비밀번호 재설정 코드", message.getSubject());
                Matcher matcher = CODE.matcher((String) message.getContent());
                assertTrue(matcher.find(), "메일 본문에 6자리 코드가 있다");
                return matcher.group(1);
            }
            Thread.sleep(50);
        }
        throw new AssertionError("reset mail did not arrive");
    }

    private static String wrong(String code) {
        return "%06d".formatted((Integer.parseInt(code) + 1) % 1_000_000);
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

        admin.update("update public.password_reset_codes set expires_at = now() - interval '1 second' where user_id = ?",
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

        admin.update("update public.password_reset_codes set created_at = now() - interval '2 minutes' where user_id = ?",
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
