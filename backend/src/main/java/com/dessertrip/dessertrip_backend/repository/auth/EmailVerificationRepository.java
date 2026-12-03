package com.dessertrip.dessertrip_backend.repository.auth;

import com.dessertrip.dessertrip_backend.entity.auth.EmailVerification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

    /** 가장 최근에 보낸 인증번호 */
    Optional<EmailVerification> findFirstByEmailAndPurposeOrderByCreatedAtDesc(String email, String purpose);

    /** 최근 N시간 발송 횟수 (발송 횟수 제한용) */
    long countByEmailAndPurposeAndCreatedAtAfter(String email, String purpose, LocalDateTime after);

    Optional<EmailVerification> findByTokenHash(String tokenHash);
}
