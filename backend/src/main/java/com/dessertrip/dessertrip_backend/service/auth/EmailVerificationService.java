package com.dessertrip.dessertrip_backend.service.auth;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.dto.auth.AuthDtos.SendCodeResponse;
import com.dessertrip.dessertrip_backend.dto.auth.AuthDtos.VerifyCodeResponse;
import com.dessertrip.dessertrip_backend.entity.auth.EmailVerification;
import com.dessertrip.dessertrip_backend.repository.auth.EmailVerificationRepository;
import com.dessertrip.dessertrip_backend.repository.collect.UserRepository;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class EmailVerificationService {

    public static final String PURPOSE_SIGNUP = "SIGNUP";
    public static final String PURPOSE_PASSWORD_RESET = "PASSWORD_RESET";

    private static final int CODE_VALID_SEC = 300;     // 인증번호 유효 5분
    private static final int RESEND_SEC = 60;          // 재발송 60초 제한
    private static final int TOKEN_VALID_SEC = 600;    // verification_token 유효 10분
    private static final int MAX_ATTEMPTS = 5;         // 틀린 횟수 제한
    private static final int MAX_SENDS_PER_HOUR = 10;   // 이메일당 시간당 발송 제한

    private final EmailVerificationRepository repository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final SecureRandom random = new SecureRandom();

    public EmailVerificationService(EmailVerificationRepository repository,
                                    UserRepository userRepository,
                                    PasswordEncoder passwordEncoder,
                                    MailService mailService) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailService = mailService;
    }

    /** 이메일 공백 제거 + 소문자. 형식이 틀리면 VALIDATION_FAILED */
    public static String normalizeEmail(String email) {
        if (email == null || !email.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "user_email", "이메일 형식이 올바르지 않습니다.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static void checkPurpose(String purpose) {
        if (!PURPOSE_SIGNUP.equals(purpose) && !PURPOSE_PASSWORD_RESET.equals(purpose)) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "purpose", "SIGNUP 또는 PASSWORD_RESET 이어야 합니다.");
        }
    }

    /** 인증번호 발송 */
    @Transactional
    public SendCodeResponse send(String rawEmail, String purpose) {
        String email = normalizeEmail(rawEmail);
        checkPurpose(purpose);

        boolean registered = userRepository.existsByEmail(email);
        if (PURPOSE_SIGNUP.equals(purpose) && registered) {
            throw new ApiException(ErrorCode.EMAIL_DUPLICATED);
        }

        LocalDateTime now = LocalDateTime.now();

        // 재발송 60초 제한 (가입 여부와 상관없이 동일하게 적용)
        EmailVerification latest = repository
                .findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, purpose).orElse(null);
        if (latest != null && latest.getCreatedAt().plusSeconds(RESEND_SEC).isAfter(now)) {
            throw new ApiException(ErrorCode.RESEND_TOO_FAST);
        }

        // 시간당 발송 횟수 제한
        if (repository.countByEmailAndPurposeAndCreatedAtAfter(email, purpose, now.minusHours(1)) >= MAX_SENDS_PER_HOUR) {
            throw new ApiException(ErrorCode.TOO_MANY_REQUESTS);
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        repository.save(new EmailVerification(
                email, purpose, passwordEncoder.encode(code), now.plusSeconds(CODE_VALID_SEC)));

        // 비밀번호 재설정: 미가입 이메일이어도 같은 응답을 주기 위해 기록은 남기되 메일은 보내지 않는다.
        if (PURPOSE_SIGNUP.equals(purpose) || registered) {
            try {
                mailService.sendCode(email, code, purpose);
            } catch (MailException e) {
                throw new ApiException(ErrorCode.INTERNAL_ERROR, "메일 발송에 실패했습니다. 잠시 후 다시 시도해 주세요.");
            }
        }

        return new SendCodeResponse("인증번호를 발송했습니다.", CODE_VALID_SEC, RESEND_SEC);
    }

    /** 인증번호 확인 → verification_token 발급. 틀린 횟수는 예외가 나도 저장되어야 하므로 noRollbackFor */
    @Transactional(noRollbackFor = ApiException.class)
    public VerifyCodeResponse verify(String rawEmail, String code, String purpose) {
        String email = normalizeEmail(rawEmail);
        checkPurpose(purpose);

        EmailVerification v = repository
                .findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, purpose)
                .orElseThrow(() -> new ApiException(ErrorCode.VERIFICATION_CODE_INVALID));

        LocalDateTime now = LocalDateTime.now();

        if (v.getVerifiedAt() != null) {
            throw new ApiException(ErrorCode.VERIFICATION_CODE_INVALID);   // 이미 사용한 번호
        }
        if (v.getExpiresAt().isBefore(now)) {
            throw new ApiException(ErrorCode.VERIFICATION_CODE_EXPIRED);
        }
        if (v.getAttempts() >= MAX_ATTEMPTS) {
            throw new ApiException(ErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED);
        }
        if (code == null || !passwordEncoder.matches(code.trim(), v.getCodeHash())) {
            v.increaseAttempts();
            if (v.getAttempts() >= MAX_ATTEMPTS) {
                throw new ApiException(ErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED);
            }
            throw new ApiException(ErrorCode.VERIFICATION_CODE_INVALID);
        }

        String token = randomToken();
        v.markVerified(sha256(token), now.plusSeconds(TOKEN_VALID_SEC));
        return new VerifyCodeResponse(token, TOKEN_VALID_SEC);
    }

    @Transactional
    public String consume(String token, String purpose, String expectedEmail) {
        if (token == null || token.isBlank()) {
            throw new ApiException(ErrorCode.VERIFICATION_TOKEN_INVALID);
        }
        EmailVerification v = repository.findByTokenHash(sha256(token.trim()))
                .orElseThrow(() -> new ApiException(ErrorCode.VERIFICATION_TOKEN_INVALID));

        LocalDateTime now = LocalDateTime.now();
        boolean invalid = !v.getPurpose().equals(purpose)
                || v.getTokenUsedAt() != null
                || v.getTokenExpiresAt() == null
                || v.getTokenExpiresAt().isBefore(now)
                || (expectedEmail != null && !v.getEmail().equals(expectedEmail));
        if (invalid) {
            throw new ApiException(ErrorCode.VERIFICATION_TOKEN_INVALID);
        }

        v.markTokenUsed(now);
        return v.getEmail();
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
