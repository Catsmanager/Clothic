package com.clothic.backend.auth;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 메일 코드(비밀번호 재설정 S-04, 가입 확인 S-10) 설정. 메일 서버 접속 정보는 spring.mail.*에서 받고, 여기서는 보내는
 * 주소와 코드 규칙만 둔다. from이 비어 있거나 메일 서버(spring.mail.host)가 없으면 코드를 보내는 요청은 503이다.
 */
@ConfigurationProperties(prefix = "clothic.auth.email-code")
public record EmailCodeProperties(
        String from,
        @DefaultValue("15m") Duration codeTtl,
        @DefaultValue("60s") Duration resendInterval,
        @DefaultValue("5") int maxAttempts) {
}
