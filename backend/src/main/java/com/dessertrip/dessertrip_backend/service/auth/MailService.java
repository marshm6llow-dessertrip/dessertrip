package com.dessertrip.dessertrip_backend.service.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** 인증번호 메일 발송.
 * app.mail.enabled=false 이면 메일을 보내지 않고 서버 콘솔에 인증번호를 찍는다. (개발/빠른 테스트용)
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final boolean enabled;
    private final String from;

    public MailService(ObjectProvider<JavaMailSender> mailSender,
                       @Value("${app.mail.enabled:true}") boolean enabled,
                       @Value("${app.mail.from:}") String from) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.from = from;
    }

    public void sendCode(String to, String code, String purpose) {
        if (!enabled) {
            log.info("[DEV-메일 미발송] to={} purpose={} code={}", to, purpose, code);
            return;
        }

        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            throw new IllegalStateException("app.mail.enabled=true 인데 spring.mail 설정이 없습니다.");
        }

        String title = "SIGNUP".equals(purpose) ? "회원가입" : "비밀번호 재설정";

        SimpleMailMessage message = new SimpleMailMessage();
        if (!from.isBlank()) message.setFrom(from);
        message.setTo(to);
        message.setSubject("[Dessertrip] " + title + " 인증번호 안내");
        message.setText("인증번호: " + code + "\n\n5분 안에 앱에 입력해 주세요.\n본인이 요청하지 않았다면 이 메일을 무시해 주세요.");
        sender.send(message);
    }
}
