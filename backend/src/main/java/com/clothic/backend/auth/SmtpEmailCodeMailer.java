package com.clothic.backend.auth;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

/**
 * 표준 SMTP로 메일 코드를 보낸다(S-04·S-10). 2026-12-11 사용자 결정으로 운영은 Gmail SMTP를 쓰며, 업체를 바꿔도
 * spring.mail.* 설정만 바꾸면 된다. 발송은 별도 스레드 하나에서 순서대로 처리한다. 로그에는 주소·코드를 남기지 않는다.
 */
@Component
class SmtpEmailCodeMailer implements EmailCodeMailer, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailCodeMailer.class);

    private final JavaMailSender sender;
    private final EmailCodeProperties properties;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "email-code-mail");
        thread.setDaemon(true);
        return thread;
    });

    SmtpEmailCodeMailer(ObjectProvider<JavaMailSender> sender, EmailCodeProperties properties) {
        this.sender = sender.getIfAvailable();
        this.properties = properties;
    }

    @Override
    public boolean available() {
        if (properties.from() == null || properties.from().isBlank() || sender == null) {
            return false;
        }
        // 설정 파일이 빈 호스트로 발송기를 만들 수 있다. 호스트가 없으면 쓰지 않는다.
        return !(sender instanceof JavaMailSenderImpl impl) || (impl.getHost() != null && !impl.getHost().isBlank());
    }

    @Override
    public void send(String email, String code, Purpose purpose) {
        long minutes = properties.codeTtl().toMinutes();
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(email);
        if (purpose == Purpose.EMAIL_VERIFICATION) {
            message.setSubject("[Clothic] 이메일 확인 코드");
            message.setText("""
                    Clothic 가입을 마치려면 아래 코드를 앱에 입력해주세요.

                    %s

                    코드는 %d분 동안 한 번만 쓸 수 있어요.
                    가입하지 않았다면 이 메일을 무시하세요. 확인하지 않은 계정으로는 로그인할 수 없습니다.
                    """.formatted(code, minutes));
        } else {
            message.setSubject("[Clothic] 비밀번호 재설정 코드");
            message.setText("""
                    Clothic 비밀번호 재설정 코드입니다.

                    %s

                    앱의 비밀번호 재설정 화면에 입력해주세요. 코드는 %d분 동안 한 번만 쓸 수 있어요.
                    요청하지 않았다면 이 메일을 무시하세요. 비밀번호는 바뀌지 않습니다.
                    """.formatted(code, minutes));
        }
        executor.execute(() -> {
            try {
                sender.send(message);
            } catch (MailException e) {
                log.warn("email code mail was not sent: {}", e.getClass().getSimpleName());
            }
        });
    }

    @Override
    public void destroy() {
        executor.shutdown();
    }
}
