package com.example.dessertrip.ui.auth.data;

import com.example.dessertrip.ui.auth.data.AuthDtos.*;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiErrorParser;

import retrofit2.Call;

public class AuthRepository {

    private final AuthApi api;
    private final ApiErrorParser parser;

    public AuthRepository(AuthApi api, ApiErrorParser parser) {
        this.api = api;
        this.parser = parser;
    }

    // 인증번호 발송 (purpose: SIGNUP | PASSWORD_RESET)
    public Call<SendCodeResponse> sendCode(
            String email, String purpose, ApiCallback<SendCodeResponse> callback) {
        return parser.enqueue(api.sendCode(new SendCodeRequest(email, purpose)), callback);
    }

    // 인증번호 확인
    public Call<VerifyCodeResponse> verifyCode(
            String email, String code, String purpose, ApiCallback<VerifyCodeResponse> callback) {
        return parser.enqueue(api.verifyCode(new VerifyCodeRequest(email, code, purpose)), callback);
    }

    // 회원가입
    public Call<SignupResponse> signup(
            SignupRequest request, ApiCallback<SignupResponse> callback) {
        return parser.enqueue(api.signup(request), callback);
    }

    // 로그인 (토큰 저장은 호출한 화면에서 tokenStore.setAccessToken 으로 처리)
    public Call<LoginResponse> login(
            String email, String password, ApiCallback<LoginResponse> callback) {
        return parser.enqueue(api.login(new LoginRequest(email, password)), callback);
    }

    // 비밀번호 재설정
    public Call<MessageResponse> passwordResetConfirm(
            String verificationToken, String newPassword, ApiCallback<MessageResponse> callback) {
        return parser.enqueue(
                api.passwordResetConfirm(new PasswordResetConfirmRequest(verificationToken, newPassword)),
                callback);
    }

    // 이메일 중복 확인
    public Call<AvailableResponse> checkEmail(
            String email, ApiCallback<AvailableResponse> callback) {
        return parser.enqueue(api.checkEmail(email), callback);
    }

    // 닉네임 중복 확인
    public Call<AvailableResponse> checkNickname(
            String nickname, ApiCallback<AvailableResponse> callback) {
        return parser.enqueue(api.checkNickname(nickname), callback);
    }

    // 회원탈퇴
    public Call<MessageResponse> deleteAccount(
            DeleteAccountRequest request,
            ApiCallback<MessageResponse> callback) {
        return parser.enqueue(api.deleteAccount(request), callback);
    }
}