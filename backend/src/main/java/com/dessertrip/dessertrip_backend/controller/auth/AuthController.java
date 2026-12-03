package com.dessertrip.dessertrip_backend.controller.auth;

import com.dessertrip.dessertrip_backend.dto.auth.AuthDtos.*;
import com.dessertrip.dessertrip_backend.service.auth.AuthService;
import com.dessertrip.dessertrip_backend.service.auth.EmailVerificationService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.dessertrip.dessertrip_backend.service.auth.JwtProvider;
import io.jsonwebtoken.JwtException;

@RestController
@RequestMapping("/api/v1")
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService verificationService;
    private final JwtProvider jwtProvider;

    public AuthController(AuthService authService,
                          EmailVerificationService verificationService,
                          JwtProvider jwtProvider) {
        this.authService = authService;
        this.verificationService = verificationService;
        this.jwtProvider = jwtProvider;
    }

    // 인증번호 발송
    @PostMapping("/auth/email-verification/send")
    public SendCodeResponse sendCode(@RequestBody SendCodeRequest request) {
        return verificationService.send(request.userEmail(), request.purpose());
    }

    // 인증번호 확인
    @PostMapping("/auth/email-verification/verify")
    public VerifyCodeResponse verifyCode(@RequestBody VerifyCodeRequest request) {
        return verificationService.verify(request.userEmail(), request.code(), request.purpose());
    }

    // 회원가입
    @PostMapping("/auth/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public SignupResponse signup(@RequestBody SignupRequest request) {
        return authService.signup(request);
    }

    // 로그인
    @PostMapping("/auth/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        return authService.login(request.userEmail(), request.userPassword());
    }

    // 비밀번호 재설정 완료
    @PostMapping("/auth/password-reset/confirm")
    public MessageResponse confirmPasswordReset(@RequestBody PasswordResetConfirmRequest request) {
        return authService.resetPassword(request.verificationToken(), request.newPassword());
    }

    // 이메일 중복 확인
    @GetMapping("/auth/check-email")
    public AvailableResponse checkEmail(@RequestParam("user_email") String userEmail) {
        return authService.checkEmail(userEmail);
    }

    // 닉네임 중복 확인
    @GetMapping("/users/check-nickname")
    public AvailableResponse checkNickname(@RequestParam("user_name") String userName) {
        return authService.checkNickname(userName);
    }

    // 회원탈퇴
    @DeleteMapping("/users/me")
    public MessageResponse deleteAccount(
            @RequestHeader(value = "Authorization", required = false)
            String authorization,
            @RequestBody DeleteAccountRequest request) {

        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }

        Integer userId;

        try {
            String token = authorization.substring(7);
            userId = Integer.valueOf(jwtProvider.parse(token).getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다.");
        }

        return authService.deleteAccount(userId, request);
    }
}
