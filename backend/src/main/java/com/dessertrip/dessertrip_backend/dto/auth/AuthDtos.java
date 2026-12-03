package com.dessertrip.dessertrip_backend.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

/** 인증 API 요청/응답 모델 (API 명세서의 JSON 필드명 그대로) */
public final class AuthDtos {
    private AuthDtos() { }

    public record SendCodeRequest(
            @JsonProperty("user_email") String userEmail,
            String purpose) { }

    public record SendCodeResponse(
            String message,
            @JsonProperty("expires_in") int expiresIn,
            @JsonProperty("resend_available_in") int resendAvailableIn) { }

    public record VerifyCodeRequest(
            @JsonProperty("user_email") String userEmail,
            String code,
            String purpose) { }

    public record VerifyCodeResponse(
            @JsonProperty("verification_token") String verificationToken,
            @JsonProperty("expires_in") int expiresIn) { }

    public record SignupRequest(
            @JsonProperty("user_email") String userEmail,
            @JsonProperty("user_password") String userPassword,
            @JsonProperty("user_name") String userName,
            @JsonProperty("verification_token") String verificationToken,
            @JsonProperty("required_terms_agreed") boolean requiredTermsAgreed,
            @JsonProperty("privacy_policy_agreed") boolean privacyPolicyAgreed,
            @JsonProperty("age_requirement_agreed") boolean ageRequirementAgreed,
            @JsonProperty("marketing_agreed") boolean marketingAgreed) { }

    public record SignupResponse(
            @JsonProperty("user_id") Integer userId,
            @JsonProperty("user_email") String userEmail,
            @JsonProperty("user_name") String userName,
            @JsonProperty("user_friend_code") String userFriendCode,
            @JsonProperty("user_level") Integer userLevel) { }

    public record LoginRequest(
            @JsonProperty("user_email") String userEmail,
            @JsonProperty("user_password") String userPassword) { }

    public record LoginUser(
            @JsonProperty("user_id") Integer userId,
            @JsonProperty("user_name") String userName,
            @JsonProperty("user_level") Integer userLevel) { }

    public record LoginResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("token_type") String tokenType,
            @JsonProperty("expires_in") long expiresIn,
            LoginUser user) { }

    public record PasswordResetConfirmRequest(
            @JsonProperty("verification_token") String verificationToken,
            @JsonProperty("new_password") String newPassword) { }

    public record MessageResponse(String message) { }

    public record AvailableResponse(boolean available) {
        // 회원탈퇴 요청
        public record DeleteAccountRequest(
                boolean agreed,
                String reason) { }
    }
}
