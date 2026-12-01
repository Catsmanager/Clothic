package com.clothic.backend.auth;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * DELETE /api/account (F-18). 자체 인증(S-02)이 켜져 있을 때만 동작한다. Supabase 인증 설정에서는 계정이
 * Supabase에 있어 서버가 지울 수 없으므로 존재하지 않는 경로로 응답하고, 앱은 기존 delete-account 함수를 쓴다.
 * 재인증은 유효한 접근 토큰으로 대신한다(기존 계약과 같다).
 */
@RestController
public class AccountController {
    private final AuthService service;

    public AccountController(AuthService service) {
        this.service = service;
    }

    @DeleteMapping("/api/account")
    public ResponseEntity<Void> deleteAccount(@AuthenticationPrincipal Jwt jwt, HttpServletRequest request) {
        if (!service.enabled()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        for (String parameter : List.of("userId", "user_id")) {
            if (request.getParameterMap().containsKey(parameter)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "the target user comes from the token");
            }
        }
        UUID userId;
        try {
            userId = UUID.fromString(jwt.getSubject());
            if (!userId.toString().equalsIgnoreCase(jwt.getSubject())) throw new IllegalArgumentException();
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid identifier");
        }
        if (!service.deleteAccount(userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "account not found");
        return ResponseEntity.noContent().build();
    }
}
