package com.example.dessertrip.ui.auth.data;

import com.google.gson.annotations.SerializedName;

/** 인증 API의 Request/Response 모델 모음 (API 명세서 기준). 필요하면 클래스별 파일로 분리해도 된다. */
public final class AuthDtos {
    private AuthDtos() { }

    // ---------- 인증번호 ----------
    public static class SendCodeRequest {
        @SerializedName("user_email") public final String userEmail;
        public final String purpose; // SIGNUP | PASSWORD_RESET

        public SendCodeRequest(String userEmail, String purpose) {
            this.userEmail = userEmail;
            this.purpose = purpose;
        }
    }

    public static class SendCodeResponse {
        public String message;
        @SerializedName("expires_in") public int expiresIn;                  // 300
        @SerializedName("resend_available_in") public int resendAvailableIn; // 60
    }

    public static class VerifyCodeRequest {
        @SerializedName("user_email") public final String userEmail;
        public final String code;
        public final String purpose;

        public VerifyCodeRequest(String userEmail, String code, String purpose) {
            this.userEmail = userEmail;
            this.code = code;
            this.purpose = purpose;
        }
    }

    public static class VerifyCodeResponse {
        @SerializedName("verification_token") public String verificationToken;
        @SerializedName("expires_in") public int expiresIn; // 600
    }

    // ---------- 회원가입 ----------
    public static class SignupRequest {
        @SerializedName("user_email") public String userEmail;
        @SerializedName("user_password") public String userPassword;
        @SerializedName("user_name") public String userName;
        @SerializedName("verification_token") public String verificationToken;
        @SerializedName("required_terms_agreed") public boolean requiredTermsAgreed;
        @SerializedName("privacy_policy_agreed") public boolean privacyPolicyAgreed;
        @SerializedName("age_requirement_agreed") public boolean ageRequirementAgreed;
        @SerializedName("marketing_agreed") public boolean marketingAgreed;
    }

    public static class SignupResponse {
        @SerializedName("user_id") public int userId;
        @SerializedName("user_email") public String userEmail;
        @SerializedName("user_name") public String userName;
        @SerializedName("user_friend_code") public String userFriendCode;
        @SerializedName("user_level") public int userLevel;
    }

    // ---------- 로그인 ----------
    public static class LoginRequest {
        @SerializedName("user_email") public final String userEmail;
        @SerializedName("user_password") public final String userPassword;

        public LoginRequest(String userEmail, String userPassword) {
            this.userEmail = userEmail;
            this.userPassword = userPassword;
        }
    }

    public static class LoginUser {
        @SerializedName("user_id") public int userId;
        @SerializedName("user_name") public String userName;
        @SerializedName("user_level") public int userLevel;
    }

    public static class LoginResponse {
        @SerializedName("access_token") public String accessToken;
        @SerializedName("token_type") public String tokenType;
        @SerializedName("expires_in") public int expiresIn; // 604800 (7일)
        public LoginUser user;
    }

    // ---------- 비밀번호 재설정 ----------
    public static class PasswordResetConfirmRequest {
        @SerializedName("verification_token") public final String verificationToken;
        @SerializedName("new_password") public final String newPassword;

        public PasswordResetConfirmRequest(String verificationToken, String newPassword) {
            this.verificationToken = verificationToken;
            this.newPassword = newPassword;
        }
    }

    // ---------- 공통 ----------
    public static class MessageResponse {
        public String message;
    }

    public static class AvailableResponse {
        public boolean available;
    }
}