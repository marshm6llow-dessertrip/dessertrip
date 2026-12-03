package com.example.dessertrip.ui.auth.data;

import com.example.dessertrip.ui.auth.data.AuthDtos.*;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;
import retrofit2.http.HTTP;

public interface AuthApi {

    // 인증번호 발송
    @POST("api/v1/auth/email-verification/send")
    Call<SendCodeResponse> sendCode(@Body SendCodeRequest request);

    // 인증번호 확인
    @POST("api/v1/auth/email-verification/verify")
    Call<VerifyCodeResponse> verifyCode(@Body VerifyCodeRequest request);

    // 회원가입
    @POST("api/v1/auth/signup")
    Call<SignupResponse> signup(@Body SignupRequest request);

    // 로그인
    @POST("api/v1/auth/login")
    Call<LoginResponse> login(@Body LoginRequest request);

    // 비밀번호 재설정 완료
    @POST("api/v1/auth/password-reset/confirm")
    Call<MessageResponse> passwordResetConfirm(@Body PasswordResetConfirmRequest request);

    // 이메일 중복 확인
    @GET("api/v1/auth/check-email")
    Call<AvailableResponse> checkEmail(@Query("user_email") String userEmail);

    // 닉네임 중복 확인
    @GET("api/v1/users/check-nickname")
    Call<AvailableResponse> checkNickname(@Query("user_name") String userName);

    // 회원탈퇴
    @HTTP(method = "DELETE", path = "api/v1/users/me", hasBody = true)
    Call<MessageResponse> deleteAccount(@Body DeleteAccountRequest request);
}