package com.clothic.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.http.HttpResponse;
import java.util.UUID;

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
 * 가입 시 이메일 소유 확인(S-10)을 서버 소유 스키마·실제 HTTP·테스트용 SMTP 서버로 확인한다.
 * 가입하면 메일 코드를 확인해야 토큰을 받고 로그인할 수 있다. 각 테스트는 고유한 이메일을 쓴다.
 */
@EnabledIfSystemProperty(named = "clothic.test.schema", matches = "owned")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "clothic.auth.local.signing-secret=" + AuthApiTest.SECRET,
        "spring.datasource.hikari.initialization-fail-timeout=1",
})
class EmailVerificationApiTest {

    private static final String PASSWORD = "correct horse 1";
    private static final String OTHER_PASSWORD = "battery staple 2";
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
        return "verify-" + UUID.randomUUID() + "@test.local";
    }

    private static String credentials(String email, String password) {
        return JSON.createObjectNode().put("email", email).put("password", password).toString();
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return TestMail.post(port, path, body);
    }

    private int signup(String email, String password) throws Exception {
        return post("/api/auth/signup", credentials(email, password)).statusCode();
    }

    private int login(String email, String password) throws Exception {
        return post("/api/auth/login", credentials(email, password)).statusCode();
    }

    private HttpResponse<String> verify(String email, String password, String code) throws Exception {
        return post("/api/auth/verify-email/confirm", TestMail.verifyBody(email, password, code));
    }

    private int resend(String email) throws Exception {
        return post("/api/auth/verify-email/request", JSON.createObjectNode().put("email", email).toString())
                .statusCode();
    }

    private static String awaitCode(String email, int count) throws Exception {
        return TestMail.awaitCode(email, TestMail.VERIFY_SUBJECT, count);
    }

    private static int mailCount(String email) throws Exception {
        return TestMail.to(email, TestMail.VERIFY_SUBJECT).size();
    }

    /** 같은 사용자의 코드 발급 시각을 앞당겨 재발송 제한(60초)을 지난 것처럼 만든다. */
    private void allowResend(String email) {
        admin.update("""
                update public.email_codes set created_at = now() - interval '2 minutes'
                where user_id = (select id from public.users where email = ?)
                """, email);
    }

    @Test
    void signupNeedsTheEmailedCodeBeforeAnyLogin() throws Exception {
        String email = newEmail();

        HttpResponse<String> signup = post("/api/auth/signup", credentials(email, PASSWORD));
        assertEquals(202, signup.statusCode());
        assertEquals("", signup.body(), "확인 전에는 토큰을 주지 않는다");
        String code = awaitCode(email, 1);

        assertEquals(403, login(email, PASSWORD), "비밀번호가 맞아도 확인 전에는 로그인할 수 없다");
        assertEquals(401, login(email, OTHER_PASSWORD), "비밀번호가 틀리면 확인 여부를 드러내지 않는다");
        assertEquals(401, login(newEmail(), PASSWORD));
        assertEquals(0, admin.queryForObject("""
                select count(*) from public.refresh_tokens r join public.users u on u.id = r.user_id where u.email = ?
                """, Integer.class, email));

        assertEquals(400, verify(email, PASSWORD, TestMail.wrong(code)).statusCode());
        HttpResponse<String> verified = verify(email, PASSWORD, code);
        assertEquals(200, verified.statusCode(), verified.body());
        JsonNode tokens = JSON.readTree(verified.body());
        assertEquals(email, tokens.get("email").asString());
        assertEquals(200, TestTokens.get(port, "/api/me", tokens.get("accessToken").asString()).statusCode());
        assertEquals(200, TestTokens.get(port, "/api/profile", tokens.get("accessToken").asString()).statusCode());

        assertEquals(200, login(email, PASSWORD));
        assertEquals(409, signup(email, OTHER_PASSWORD), "확인한 계정의 이메일로는 다시 가입할 수 없다");
        assertEquals(200, login(email, PASSWORD), "중복 가입 시도는 비밀번호를 바꾸지 않는다");
        assertEquals(400, verify(email, OTHER_PASSWORD, code).statusCode());
    }

    @Test
    void wrongPasswordDoesNotUseUpTheOwnersCodeAttempts() throws Exception {
        String email = newEmail();
        assertEquals(202, signup(email, PASSWORD));
        String code = awaitCode(email, 1);

        for (int i = 0; i < 6; i++) {
            assertEquals(400, verify(email, OTHER_PASSWORD, code).statusCode());
        }
        assertEquals(200, verify(email, PASSWORD, code).statusCode());
    }

    @Test
    void codeStopsWorkingAfterTooManyWrongCodesUntilANewOneIsSent() throws Exception {
        String email = newEmail();
        assertEquals(202, signup(email, PASSWORD));
        String code = awaitCode(email, 1);

        for (int i = 0; i < 5; i++) {
            assertEquals(400, verify(email, PASSWORD, TestMail.wrong(code)).statusCode());
        }
        assertEquals(400, verify(email, PASSWORD, code).statusCode(), "다섯 번 틀린 뒤에는 맞는 코드도 받지 않는다");
        assertEquals(403, login(email, PASSWORD));

        allowResend(email);
        assertEquals(202, resend(email));
        String next = awaitCode(email, 2);
        assertEquals(200, verify(email, PASSWORD, next).statusCode());
    }

    @Test
    void resendOnlyMailsUnverifiedAccountsAndIsThrottled() throws Exception {
        String unverified = newEmail();
        String unknown = newEmail();
        assertEquals(202, signup(unverified, PASSWORD));
        awaitCode(unverified, 1);

        assertEquals(202, resend(unverified));
        assertEquals(202, resend(unknown));
        Thread.sleep(300);
        assertEquals(1, mailCount(unverified), "짧은 시간 안의 재요청은 메일을 다시 보내지 않는다");
        assertEquals(0, mailCount(unknown), "없는 계정에는 메일을 보내지 않는다");

        allowResend(unverified);
        assertEquals(202, resend(unverified));
        String second = awaitCode(unverified, 2);
        assertEquals(200, verify(unverified, PASSWORD, second).statusCode());

        allowResend(unverified);
        assertEquals(202, resend(unverified), "확인한 계정도 같은 응답이다");
        Thread.sleep(300);
        assertEquals(2, mailCount(unverified), "확인한 계정에는 확인 메일을 보내지 않는다");
    }

    @Test
    void signingUpAgainBeforeVerificationLetsTheMailOwnerTakeTheAddressBack() throws Exception {
        String email = newEmail();
        assertEquals(202, signup(email, OTHER_PASSWORD), "다른 사람이 먼저 이 주소로 가입해 둔다");
        String squatterCode = awaitCode(email, 1);

        allowResend(email);
        assertEquals(202, signup(email, PASSWORD), "주인이 다시 가입하면 새 비밀번호로 바뀌고 새 코드가 간다");
        String ownerCode = awaitCode(email, 2);

        assertEquals(400, verify(email, OTHER_PASSWORD, ownerCode).statusCode(), "먼저 가입한 사람의 비밀번호는 무효다");
        if (!squatterCode.equals(ownerCode)) {
            assertEquals(400, verify(email, PASSWORD, squatterCode).statusCode(), "이전 코드는 무효다");
        }
        assertEquals(200, verify(email, PASSWORD, ownerCode).statusCode());
        assertEquals(1, admin.queryForObject("select count(*) from public.users where email = ?", Integer.class, email));
    }

    @Test
    void oneAccountsCodeCannotVerifyAnother() throws Exception {
        String alice = newEmail();
        String bob = newEmail();
        assertEquals(202, signup(alice, PASSWORD));
        assertEquals(202, signup(bob, PASSWORD));
        String bobCode = awaitCode(bob, 1);

        assertEquals(400, verify(alice, PASSWORD, bobCode).statusCode());
        assertEquals(403, login(alice, PASSWORD));
        assertEquals(200, verify(bob, PASSWORD, bobCode).statusCode());
    }

    @Test
    void malformedVerificationRequestsAreRejected() throws Exception {
        String email = newEmail();
        assertEquals(202, signup(email, PASSWORD));
        String code = awaitCode(email, 1);

        assertEquals(400, post("/api/auth/verify-email/confirm", credentials(email, PASSWORD)).statusCode());
        assertEquals(400, post("/api/auth/verify-email/confirm", JSON.createObjectNode().put("email", email)
                .put("password", PASSWORD).put("code", code).put("userId", UUID.randomUUID().toString()).toString())
                .statusCode(), "허용하지 않은 키는 거부한다");
        assertEquals(400, post("/api/auth/verify-email/request", "{}").statusCode());
        assertEquals(400, post("/api/auth/verify-email/request", "{\"email\":\"not-an-email\"}").statusCode());
        assertEquals(200, verify(email, PASSWORD, code).statusCode(), "형식 오류는 코드 시도 횟수를 쓰지 않는다");
    }
}
