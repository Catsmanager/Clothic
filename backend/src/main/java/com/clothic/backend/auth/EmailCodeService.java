package com.clothic.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

/**
 * 메일 6자리 코드의 발급·확인(S-04·S-10). DB에는 서버 서명 키로 만든 사용자·용도별 HMAC만 남긴다.
 * 호출하는 쪽이 트랜잭션과 실패 처리(시도 횟수 보존)를 정한다.
 */
@Component
class EmailCodeService {

    static final class UnavailableException extends RuntimeException {
    }

    private final LocalAuthProperties local;
    private final EmailCodeProperties properties;
    private final EmailCodeStore codes;
    private final EmailCodeMailer mailer;
    private final SecureRandom random = new SecureRandom();

    EmailCodeService(LocalAuthProperties local, EmailCodeProperties properties, EmailCodeStore codes,
            EmailCodeMailer mailer) {
        this.local = local;
        this.properties = properties;
        this.codes = codes;
        this.mailer = mailer;
    }

    /** 메일을 보낼 수 없으면 UnavailableException. 코드가 필요한 요청을 처리하기 전에 부른다. */
    void requireAvailable() {
        if (!mailer.available()) {
            throw new UnavailableException();
        }
    }

    /** 새 코드를 만들어 보낸다. 같은 용도로 최근에 보냈으면 보내지 않는다. */
    void issue(UUID userId, String email, EmailCodeMailer.Purpose purpose) {
        String code = "%06d".formatted(random.nextInt(1_000_000));
        boolean created = codes.replace(userId, purpose, hash(userId, purpose, code),
                properties.codeTtl().toSeconds(), properties.resendInterval().toSeconds());
        if (created) {
            mailer.send(email, code, purpose);
        }
    }

    /** 최신 유효 코드와 맞으면 사용 처리하고 true. 틀린 입력도 시도 횟수에 들어간다. */
    boolean consume(UUID userId, EmailCodeMailer.Purpose purpose, String code) {
        Optional<EmailCodeStore.Pending> pending = codes.attempt(userId, purpose, properties.maxAttempts());
        if (pending.isEmpty() || !AuthRequests.isEmailCodeShape(code)) {
            return false;
        }
        byte[] expected = pending.get().codeHash().getBytes(StandardCharsets.US_ASCII);
        byte[] actual = hash(userId, purpose, code).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, actual) && codes.markUsed(pending.get().id());
    }

    /** 사용자·용도별로 다른 HMAC-SHA256. DB만 유출되면 6자리 코드를 미리 계산한 표로 되돌릴 수 없다. */
    private String hash(UUID userId, EmailCodeMailer.Purpose purpose, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(local.secretBytes(), "HmacSHA256"));
            return HexFormat.of().formatHex(
                    mac.doFinal((purpose.value + ":" + userId + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
