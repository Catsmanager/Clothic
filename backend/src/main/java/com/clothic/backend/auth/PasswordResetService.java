package com.clothic.backend.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이메일 6자리 코드로 비밀번호를 재설정한다(S-04, 2026-12-11 사용자 결정). 자체 인증 설정에서만 동작한다.
 * 요청 응답은 가입 여부와 관계없이 같고, 확인 실패는 원인(없는 계정·틀린 코드·만료·시도 초과)을 구분하지 않는다.
 * 코드를 메일로 받았으므로 아직 확인하지 않은 계정은 이메일 확인도 함께 마친다(S-10).
 */
@Service
public class PasswordResetService {

    static final class InvalidResetException extends RuntimeException {
    }

    private final AccountStore accounts;
    private final EmailCodeService codes;
    private final RefreshTokenStore refreshTokens;
    private final PasswordEncoder passwords = new BCryptPasswordEncoder();

    PasswordResetService(AccountStore accounts, EmailCodeService codes, RefreshTokenStore refreshTokens) {
        this.accounts = accounts;
        this.codes = codes;
        this.refreshTokens = refreshTokens;
    }

    /** 비밀번호가 있는 계정이면 새 코드를 만들어 보낸다. 없는 계정·최근 발송이면 조용히 끝낸다. */
    public void request(String email) {
        codes.requireAvailable();
        findAccount(email).ifPresent(account -> codes.issue(account.id(), account.email(),
                EmailCodeMailer.Purpose.PASSWORD_RESET));
    }

    /**
     * 코드가 맞으면 비밀번호를 바꾸고 그 사용자의 모든 갱신 토큰을 폐기한다. 틀린 시도도 횟수에 남도록 실패 예외에서는
     * 되돌리지 않는다.
     */
    @Transactional(noRollbackFor = InvalidResetException.class)
    public void confirm(AuthRequests.PasswordReset reset) {
        Optional<AccountStore.Account> account = findAccount(reset.email());
        if (account.isEmpty()) {
            throw new InvalidResetException();
        }
        UUID userId = account.get().id();
        if (!codes.consume(userId, EmailCodeMailer.Purpose.PASSWORD_RESET, reset.code())) {
            throw new InvalidResetException();
        }
        if (accounts.resetPassword(userId, passwords.encode(reset.newPassword())) != 1) {
            throw new IllegalStateException("unexpected password update count");
        }
        refreshTokens.revokeAll(userId);
    }

    private Optional<AccountStore.Account> findAccount(String email) {
        return accounts.findByEmail(email).filter(found -> found.passwordHash() != null);
    }
}
