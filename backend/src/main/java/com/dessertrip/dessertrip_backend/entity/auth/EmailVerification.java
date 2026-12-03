package com.dessertrip.dessertrip_backend.entity.auth;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** 이메일 인증: 인증번호(해시)와, 인증 성공 후 발급되는 verification_token(해시)을 한 행에 저장 */
@Entity
@Table(name = "email_verification")
public class EmailVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "purpose", nullable = false, length = 20)
    private String purpose; // SIGNUP | PASSWORD_RESET

    @Column(name = "code_hash", nullable = false, length = 100)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "attempts", nullable = false)
    private int attempts = 0;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "token_hash", length = 100)
    private String tokenHash;

    @Column(name = "token_expires_at")
    private LocalDateTime tokenExpiresAt;

    @Column(name = "token_used_at")
    private LocalDateTime tokenUsedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected EmailVerification() { }

    public EmailVerification(String email, String purpose, String codeHash, LocalDateTime expiresAt) {
        this.email = email;
        this.purpose = purpose;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.createdAt = LocalDateTime.now();
    }

    public void increaseAttempts() { this.attempts++; }

    public void markVerified(String tokenHash, LocalDateTime tokenExpiresAt) {
        this.verifiedAt = LocalDateTime.now();
        this.tokenHash = tokenHash;
        this.tokenExpiresAt = tokenExpiresAt;
    }

    public void markTokenUsed(LocalDateTime when) { this.tokenUsedAt = when; }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPurpose() { return purpose; }
    public String getCodeHash() { return codeHash; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public int getAttempts() { return attempts; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public String getTokenHash() { return tokenHash; }
    public LocalDateTime getTokenExpiresAt() { return tokenExpiresAt; }
    public LocalDateTime getTokenUsedAt() { return tokenUsedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
