package com.clothic.backend.auth;

/** 재설정 코드를 사용자에게 전달한다(S-04). 운영은 SMTP, 테스트는 대체 구현을 쓴다. */
interface PasswordResetMailer {

    /** 발송 수단이 설정되어 있는지. false면 재설정 요청을 받지 않는다. */
    boolean available();

    /** 응답 시간으로 가입 여부가 드러나지 않도록 요청 처리와 분리해 보낸다. 실패는 기록만 하고 호출자에게 알리지 않는다. */
    void send(String email, String code);
}
