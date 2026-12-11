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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;

import org.springframework.test.context.DynamicPropertyRegistry;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetupTest;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 자체 인증 테스트가 함께 쓰는 테스트용 SMTP 서버(GreenMail)와 메일 코드 도우미(S-04·S-10). 서버는 운영과 같은 SMTP
 * 경로로 메일을 보내고, 테스트는 받은 메일에서 6자리 코드를 꺼낸다. 테스트마다 고유한 이메일을 쓰므로 함께 써도 섞이지 않는다.
 */
final class TestMail {

    static final String FROM = "noreply@clothic.test";
    static final String RESET_SUBJECT = "[Clothic] 비밀번호 재설정 코드";
    static final String VERIFY_SUBJECT = "[Clothic] 이메일 확인 코드";

    private static final Pattern CODE = Pattern.compile("(?m)^\\s*([0-9]{6})\\s*$");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final GreenMail SMTP = new GreenMail(ServerSetupTest.SMTP.dynamicPort());

    static {
        SMTP.start();
        Runtime.getRuntime().addShutdownHook(new Thread(SMTP::stop));
    }

    private TestMail() {
    }

    /** 서버가 이 테스트 SMTP 서버로 보내도록 설정한다. */
    static void register(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", () -> "127.0.0.1");
        registry.add("spring.mail.port", () -> SMTP.getSmtp().getPort());
        registry.add("spring.mail.properties.mail.smtp.auth", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.enable", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.required", () -> "false");
        registry.add("clothic.auth.email-code.from", () -> FROM);
    }

    static List<MimeMessage> to(String email, String subject) throws Exception {
        List<MimeMessage> found = new ArrayList<>();
        for (MimeMessage message : SMTP.getReceivedMessages()) {
            if (message.getRecipients(Message.RecipientType.TO)[0].toString().equals(email)
                    && subject.equals(message.getSubject())) {
                found.add(message);
            }
        }
        return found;
    }

    /** 발송은 요청과 분리되어 있으므로 도착을 기다린다. 해당 제목의 count번째 메일의 코드를 돌려준다. */
    static String awaitCode(String email, String subject, int count) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (System.nanoTime() < deadline) {
            List<MimeMessage> messages = to(email, subject);
            if (messages.size() >= count) {
                MimeMessage message = messages.get(count - 1);
                assertEquals(FROM, message.getFrom()[0].toString());
                Matcher matcher = CODE.matcher((String) message.getContent());
                assertTrue(matcher.find(), "메일 본문에 6자리 코드가 있다");
                return matcher.group(1);
            }
            Thread.sleep(50);
        }
        throw new AssertionError("mail did not arrive: " + subject);
    }

    /** 이메일과 무관한 다른 6자리 코드. */
    static String wrong(String code) {
        return "%06d".formatted((Integer.parseInt(code) + 1) % 1_000_000);
    }

    static HttpResponse<String> post(int port, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    static String verifyBody(String email, String password, String code) {
        return JSON.createObjectNode().put("email", email).put("password", password).put("code", code).toString();
    }

    /** 가입(202) → 확인 메일의 코드 → 확인(200)까지 마치고 토큰 응답을 돌려준다(S-10). */
    static JsonNode signupVerified(int port, String email, String password) throws Exception {
        int before = to(email, VERIFY_SUBJECT).size();
        HttpResponse<String> signup = post(port, "/api/auth/signup",
                JSON.createObjectNode().put("email", email).put("password", password).toString());
        assertEquals(202, signup.statusCode(), signup.body());
        String code = awaitCode(email, VERIFY_SUBJECT, before + 1);
        HttpResponse<String> verified = post(port, "/api/auth/verify-email/confirm", verifyBody(email, password, code));
        assertEquals(200, verified.statusCode(), verified.body());
        return JSON.readTree(verified.body());
    }
}
