package com.clothic.backend.auth;

/** 메일 코드를 사용자에게 전달한다(S-04·S-10). 운영은 SMTP, 테스트는 테스트용 SMTP 서버를 쓴다. */
interface EmailCodeMailer {

    /** 코드의 용도. DB의 email_codes.purpose 값과 같다. */
    enum Purpose {
        PASSWORD_RESET("password_reset"),
        EMAIL_VERIFICATION("email_verification");

        final String value;

        Purpose(String value) {
            this.value = value;
        }
    }

    /** 발송 수단이 설정되어 있는지. false면 코드를 보내야 하는 요청을 받지 않는다. */
    boolean available();

    /** 응답 시간으로 가입 여부가 드러나지 않도록 요청 처리와 분리해 보낸다. 실패는 기록만 하고 호출자에게 알리지 않는다. */
    void send(String email, String code, Purpose purpose);
}
