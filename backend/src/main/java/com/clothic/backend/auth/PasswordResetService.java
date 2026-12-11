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

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이메일 6자리 코드로 비밀번호를 재설정한다(S-04, 2026-12-11 사용자 결정). 자체 인증 설정에서만 동작한다.
 * 요청 응답은 가입 여부와 관계없이 같고, 확인 실패는 원인(없는 계정·틀린 코드·만료·시도 초과)을 구분하지 않는다.
 */
@Service
public class PasswordResetService {

    static final class InvalidResetException extends RuntimeException {
    }

    static final class UnavailableException extends RuntimeException {
    }

    private final LocalAuthProperties local;
    private final PasswordResetProperties properties;
    private final AccountStore accounts;
    private final PasswordResetCodeStore codes;
    private final RefreshTokenStore refreshTokens;
    private final PasswordResetMailer mailer;
    private final PasswordEncoder passwords = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    PasswordResetService(LocalAuthProperties local, PasswordResetProperties properties, AccountStore accounts,
            PasswordResetCodeStore codes, RefreshTokenStore refreshTokens, PasswordResetMailer mailer) {
        this.local = local;
        this.properties = properties;
        this.accounts = accounts;
        this.codes = codes;
        this.refreshTokens = refreshTokens;
        this.mailer = mailer;
    }

    public boolean enabled() {
        return local.enabled();
    }

    /** 비밀번호가 있는 계정이면 새 코드를 만들어 보낸다. 없는 계정·최근 발송이면 조용히 끝낸다. */
    public void request(String email) {
        if (!mailer.available()) {
            throw new UnavailableException();
        }
        Optional<AccountStore.Account> account = accounts.findByEmail(email)
                .filter(found -> found.passwordHash() != null);
        if (account.isEmpty()) {
            return;
        }
        UUID userId = account.get().id();
        String code = "%06d".formatted(random.nextInt(1_000_000));
        boolean created = codes.replace(userId, codeHash(userId, code), properties.codeTtl().toSeconds(),
                properties.resendInterval().toSeconds());
        if (created) {
            mailer.send(account.get().email(), code);
        }
    }

    /**
     * 코드가 맞으면 비밀번호를 바꾸고 그 사용자의 모든 갱신 토큰을 폐기한다. 틀린 시도도 횟수에 남도록 실패 예외에서는
     * 되돌리지 않는다.
     */
    @Transactional(noRollbackFor = InvalidResetException.class)
    public void confirm(AuthRequests.PasswordReset reset) {
        Optional<AccountStore.Account> account = accounts.findByEmail(reset.email())
                .filter(found -> found.passwordHash() != null);
        if (account.isEmpty()) {
            throw new InvalidResetException();
        }
        UUID userId = account.get().id();
        Optional<PasswordResetCodeStore.Pending> pending = codes.attempt(userId, properties.maxAttempts());
        if (pending.isEmpty() || !AuthRequests.isResetCodeShape(reset.code())) {
            throw new InvalidResetException();
        }
        byte[] expected = pending.get().codeHash().getBytes(StandardCharsets.US_ASCII);
        byte[] actual = codeHash(userId, reset.code()).getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(expected, actual) || !codes.markUsed(pending.get().id())) {
            throw new InvalidResetException();
        }
        if (accounts.updatePasswordHash(userId, passwords.encode(reset.newPassword())) != 1) {
            throw new IllegalStateException("unexpected password update count");
        }
        refreshTokens.revokeAll(userId);
    }

    /** 사용자별로 다른 HMAC-SHA256. DB만 유출되면 6자리 코드를 미리 계산한 표로 되돌릴 수 없다. */
    private String codeHash(UUID userId, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(local.secretBytes(), "HmacSHA256"));
            return HexFormat.of().formatHex(
                    mac.doFinal(("password-reset:" + userId + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
