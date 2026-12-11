package com.clothic.backend.auth;

import java.util.Map;
import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * POST /api/auth/signup·login·refresh·logout (S-02), password-reset/request·confirm (S-04),
 * verify-email/request·confirm (S-10). 자체 인증 설정이 꺼져 있으면 존재하지 않는 경로로 응답한다.
 * 로그인 실패는 없는 이메일과 틀린 비밀번호를 구분하지 않는다.
 */
@RestController
@RequestMapping(value = "/api/auth", consumes = MediaType.APPLICATION_JSON_VALUE)
public class AuthController {

    private final AuthService service;
    private final PasswordResetService passwordReset;

    public AuthController(AuthService service, PasswordResetService passwordReset) {
        this.service = service;
        this.passwordReset = passwordReset;
    }

    /** 가입(S-10): 확인 코드를 메일로 보내고 202. 토큰은 이메일 확인(verify-email/confirm) 후에 발급한다. */
    @PostMapping("/signup")
    public ResponseEntity<Void> signup(@RequestBody Map<String, Object> body) {
        AuthRequests.Credentials credentials = parse(body, AuthRequests::signup);
        try {
            service.signup(credentials);
        } catch (AuthService.EmailTakenException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "an account with this email already exists");
        } catch (EmailCodeService.UnavailableException e) {
            throw mailUnavailable();
        }
        return ResponseEntity.accepted().build();
    }

    /** 비밀번호가 맞지만 이메일을 확인하지 않은 계정은 403이다(비밀번호가 틀리면 가입 여부와 관계없이 401). */
    @PostMapping(value = "/login", produces = MediaType.APPLICATION_JSON_VALUE)
    public TokenResponse login(@RequestBody Map<String, Object> body) {
        AuthRequests.Credentials credentials = parse(body, AuthRequests::login);
        try {
            return service.login(credentials);
        } catch (AuthService.InvalidCredentialsException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "email or password is incorrect");
        } catch (AuthService.EmailNotVerifiedException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "email is not verified");
        }
    }

    /** 가입 확인 코드 재발송(S-10). 가입 여부와 관계없이 202다. */
    @PostMapping("/verify-email/request")
    public ResponseEntity<Void> requestEmailVerification(@RequestBody Map<String, Object> body) {
        String email = parse(body, AuthRequests::codeRequestEmail);
        try {
            service.requestVerification(email);
        } catch (EmailCodeService.UnavailableException e) {
            throw mailUnavailable();
        }
        return ResponseEntity.accepted().build();
    }

    /** 가입 확인(S-10): 이메일·비밀번호·코드가 맞으면 200 토큰 응답. 실패 원인은 구분하지 않고 400이다. */
    @PostMapping(value = "/verify-email/confirm", produces = MediaType.APPLICATION_JSON_VALUE)
    public TokenResponse confirmEmailVerification(@RequestBody Map<String, Object> body) {
        AuthRequests.EmailVerification verification = parse(body, AuthRequests::emailVerification);
        try {
            return service.verifyEmail(verification);
        } catch (AuthService.InvalidVerificationException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "code or password is not valid");
        }
    }

    @PostMapping(value = "/refresh", produces = MediaType.APPLICATION_JSON_VALUE)
    public TokenResponse refresh(@RequestBody Map<String, Object> body) {
        String refreshToken = parse(body, AuthRequests::refreshToken);
        try {
            return service.refresh(refreshToken);
        } catch (AuthService.InvalidCredentialsException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "refresh token is not valid");
        }
    }

    /** 토큰이 유효했는지와 관계없이 204다. 이미 발급된 접근 토큰은 만료 시각까지 유효하다. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody Map<String, Object> body) {
        service.logout(parse(body, AuthRequests::refreshToken));
        return ResponseEntity.noContent().build();
    }

    /** 재설정 코드 메일 요청(S-04). 가입 여부와 관계없이 202다. 메일 발송 설정이 없으면 503. */
    @PostMapping("/password-reset/request")
    public ResponseEntity<Void> requestPasswordReset(@RequestBody Map<String, Object> body) {
        String email = parse(body, AuthRequests::codeRequestEmail);
        try {
            passwordReset.request(email);
        } catch (EmailCodeService.UnavailableException e) {
            throw mailUnavailable();
        }
        return ResponseEntity.accepted().build();
    }

    /** 코드 확인과 새 비밀번호 설정(S-04). 성공하면 204이고 기존 로그인은 모두 끝난다. 실패 원인은 구분하지 않는다. */
    @PostMapping("/password-reset/confirm")
    public ResponseEntity<Void> confirmPasswordReset(@RequestBody Map<String, Object> body) {
        AuthRequests.PasswordReset reset = parse(body, AuthRequests::passwordReset);
        try {
            passwordReset.confirm(reset);
        } catch (PasswordResetService.InvalidResetException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "code is not valid or has expired");
        }
        return ResponseEntity.noContent().build();
    }

    private static ResponseStatusException mailUnavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "email delivery is not available");
    }

    private <T> T parse(Map<String, Object> body, Function<Map<String, Object>, T> parser) {
        if (!service.enabled()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        try {
            return parser.apply(body);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }
}
