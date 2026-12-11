package com.clothic.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이메일 계정의 가입·로그인과 토큰 발급·갱신·폐기(S-02). 자체 인증 설정이 켜져 있을 때만 동작한다.
 * 비밀번호는 BCrypt 해시로만, 갱신 토큰은 SHA-256 해시로만 저장한다.
 * 가입하면 메일 코드로 이메일 소유를 확인한 뒤에야 토큰을 발급한다(S-10, 2026-12-11 사용자 결정).
 */
@Service
public class AuthService {

    /** 폐기 직후 같은 토큰이 다시 오는 것은 같은 기기의 동시 갱신으로 본다. 그보다 늦으면 탈취로 본다. */
    static final long REUSE_GRACE_SECONDS = 10;

    static final class EmailTakenException extends RuntimeException {
    }

    static final class InvalidCredentialsException extends RuntimeException {
    }

    /** 비밀번호는 맞지만 이메일을 아직 확인하지 않은 계정. */
    static final class EmailNotVerifiedException extends RuntimeException {
    }

    /** 가입 확인 실패. 틀린 비밀번호·없는 계정·틀린 코드·만료·시도 초과를 구분하지 않는다. */
    static final class InvalidVerificationException extends RuntimeException {
    }

    private final LocalAuthProperties properties;
    private final AccountStore accounts;
    private final RefreshTokenStore refreshTokens;
    private final AccessTokenIssuer accessTokens;
    private final EmailCodeService codes;
    private final PasswordEncoder passwords = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();
    /** 없는 이메일로 로그인해도 해시 비교를 한 번 수행해, 응답 시간으로 가입 여부가 드러나지 않게 한다. */
    private final String placeholderHash = passwords.encode(UUID.randomUUID().toString());

    AuthService(LocalAuthProperties properties, AccountStore accounts, RefreshTokenStore refreshTokens,
            AccessTokenIssuer accessTokens, EmailCodeService codes) {
        this.properties = properties;
        this.accounts = accounts;
        this.refreshTokens = refreshTokens;
        this.accessTokens = accessTokens;
        this.codes = codes;
    }

    public boolean enabled() {
        return properties.enabled();
    }

    /**
     * 확인하지 않은 계정을 만들고 확인 코드를 메일로 보낸다. 토큰은 발급하지 않는다.
     * 같은 이메일의 미확인 계정이 이미 있으면 새 비밀번호로 바꾸고 코드를 다시 보낸다. 코드는 메일 주인만 받으므로
     * 남이 먼저 가입해 둔 주소도 주인이 되찾을 수 있다. 이미 확인한 계정이면 EmailTakenException.
     * 한 문장씩 실행한다: 중복 키 오류 뒤에도 같은 연결로 기존 계정을 조회해야 하기 때문이다.
     */
    public void signup(AuthRequests.Credentials credentials) {
        codes.requireAvailable();
        String passwordHash = passwords.encode(credentials.password());
        UUID userId;
        try {
            userId = accounts.create(credentials.email(), passwordHash);
        } catch (DuplicateKeyException e) {
            Optional<AccountStore.Account> existing = accounts.findByEmail(credentials.email());
            if (existing.isEmpty() || existing.get().verified()
                    || accounts.replaceUnverifiedPassword(existing.get().id(), passwordHash) != 1) {
                throw new EmailTakenException();
            }
            userId = existing.get().id();
        }
        codes.issue(userId, credentials.email(), EmailCodeMailer.Purpose.EMAIL_VERIFICATION);
    }

    /** 확인하지 않은 계정이면 확인 코드를 다시 보낸다. 없는 계정·확인한 계정·최근 발송이면 조용히 끝낸다. */
    public void requestVerification(String email) {
        codes.requireAvailable();
        accounts.findByEmail(email)
                .filter(account -> account.passwordHash() != null && !account.verified())
                .ifPresent(account -> codes.issue(account.id(), account.email(),
                        EmailCodeMailer.Purpose.EMAIL_VERIFICATION));
    }

    /**
     * 비밀번호와 확인 코드가 맞으면 이메일 확인을 표시하고 토큰을 발급한다. 비밀번호가 틀리면 코드 시도 횟수를 쓰지
     * 않는다(남이 주인의 시도 기회를 없앨 수 없게). 이미 확인한 계정이면 로그인과 같다. 틀린 코드도 횟수에 남는다.
     */
    @Transactional(noRollbackFor = InvalidVerificationException.class)
    public TokenResponse verifyEmail(AuthRequests.EmailVerification verification) {
        Optional<AccountStore.Account> account = matchingAccount(
                new AuthRequests.Credentials(verification.email(), verification.password()));
        if (account.isEmpty()) {
            throw new InvalidVerificationException();
        }
        UUID userId = account.get().id();
        if (!account.get().verified()) {
            if (!codes.consume(userId, EmailCodeMailer.Purpose.EMAIL_VERIFICATION, verification.code())) {
                throw new InvalidVerificationException();
            }
            accounts.markVerified(userId);
        }
        return issue(userId, account.get().email(), UUID.randomUUID());
    }

    /** 비밀번호가 틀리면 InvalidCredentialsException, 맞지만 이메일을 확인하지 않았으면 EmailNotVerifiedException. */
    public TokenResponse login(AuthRequests.Credentials credentials) {
        AccountStore.Account account = matchingAccount(credentials).orElseThrow(InvalidCredentialsException::new);
        if (!account.verified()) {
            throw new EmailNotVerifiedException();
        }
        return issue(account.id(), account.email(), UUID.randomUUID());
    }

    /** 비밀번호가 맞는 계정. 없는 이메일에도 해시 비교를 한 번 해서 응답 시간으로 가입 여부가 드러나지 않게 한다. */
    private Optional<AccountStore.Account> matchingAccount(AuthRequests.Credentials credentials) {
        Optional<AccountStore.Account> account = accounts.findByEmail(credentials.email());
        String storedHash = account.map(AccountStore.Account::passwordHash).orElse(null);
        boolean comparable = storedHash != null && !AuthRequests.passwordTooLong(credentials.password());
        boolean matches = passwords.matches(
                comparable ? credentials.password() : "", comparable ? storedHash : placeholderHash);
        return comparable && matches ? account : Optional.empty();
    }

    public TokenResponse refresh(String refreshToken) {
        String currentHash = sha256(refreshToken);
        String next = newRefreshToken();
        Optional<RefreshTokenStore.Owner> owner = refreshTokens.rotate(
                currentHash, sha256(next), properties.refreshTokenTtl().toSeconds());
        if (owner.isEmpty()) {
            refreshTokens.revokeFamilyIfReused(currentHash, REUSE_GRACE_SECONDS);
            throw new InvalidCredentialsException();
        }
        UUID userId = owner.get().userId();
        return new TokenResponse(userId, accounts.findEmail(userId).orElse(null),
                accessTokens.issue(userId), accessTokens.expiresInSeconds(), next);
    }

    /** 본인 계정과 모든 데이터를 지운다. 없는 계정이면 false. 이미 발급된 접근 토큰은 만료 시각까지 남는다. */
    @Transactional
    public boolean deleteAccount(UUID userId) {
        int deleted = accounts.delete(userId);
        // 기본 키 조건이므로 2행 이상은 불가능하다. 발생하면 되돌린다.
        if (deleted > 1) throw new IllegalStateException("unexpected delete count");
        return deleted == 1;
    }

    public void logout(String refreshToken) {
        refreshTokens.revoke(sha256(refreshToken));
    }

    private TokenResponse issue(UUID userId, String email, UUID familyId) {
        String refreshToken = newRefreshToken();
        refreshTokens.save(userId, familyId, sha256(refreshToken), properties.refreshTokenTtl().toSeconds());
        return new TokenResponse(userId, email, accessTokens.issue(userId), accessTokens.expiresInSeconds(),
                refreshToken);
    }

    private String newRefreshToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
