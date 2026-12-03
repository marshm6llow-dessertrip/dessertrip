package com.example.dessertrip.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.dessertrip.MainActivity;
import com.example.dessertrip.R;
import com.example.dessertrip.databinding.ActivityLoginBinding;
import com.example.dessertrip.ui.auth.data.AuthDtos.LoginResponse;
import com.example.dessertrip.ui.auth.data.AuthRepository;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;
import com.example.dessertrip.ui.collect.core.network.TokenStore;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding b;
    private boolean pwVisible = false;
    private boolean loggingIn = false;

    private AuthRepository authRepository;
    private TokenStore tokenStore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        authRepository = getAuthRepository();
        tokenStore = getTokenStore();

        // 뒤로가기
        b.btnBack.setOnClickListener(v -> finish());

        // 비밀번호 보기 토글
        b.ivPwToggle.setOnClickListener(v -> togglePassword());

        // 로그인
        b.btnLogin.setOnClickListener(v -> attemptLogin());

        // 비밀번호 재설정 연결
        b.tvFindPw.setOnClickListener(v ->
                startActivity(new Intent(this, ResetPasswordActivity.class)));

        // 회원가입 연결
        b.tvGoSignUp.setOnClickListener(v -> {
            startActivity(new Intent(this, SignUpActivity.class));
            finish();
        });
    }

    private AuthRepository getAuthRepository() {
        return DessertApplication.container(this).authRepository;
    }

    private TokenStore getTokenStore() {
        return DessertApplication.container(this).tokenStore;
    }

    private String codeOf(ApiError e) {
        return e.code == null ? "" : e.code;
    }

    private void togglePassword() {
        pwVisible = !pwVisible;
        if (pwVisible) {
            b.etPassword.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            b.ivPwToggle.setImageResource(R.drawable.ic_visibility);
        } else {
            b.etPassword.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            b.ivPwToggle.setImageResource(R.drawable.ic_visibility_off);
        }
        // 토글 후 커서가 맨 앞으로 가는 것 방지
        b.etPassword.setSelection(b.etPassword.getText().length());
    }

    private void attemptLogin() {
        if (loggingIn) return;

        String email = b.etEmail.getText().toString().trim();
        String pw = b.etPassword.getText().toString();

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.etEmail.setError("이메일 형식을 확인해 주세요");
            b.etEmail.requestFocus();
            return;
        }
        if (pw.isEmpty()) {
            b.etPassword.setError("비밀번호를 입력해 주세요");
            b.etPassword.requestFocus();
            return;
        }

        // 만료된 토큰 비움
        tokenStore.clear();

        setLoading(true);

        authRepository.login(email, pw, new ApiCallback<LoginResponse>() {
            @Override
            public void onSuccess(LoginResponse r) {
                if (isFinishing() || isDestroyed()) return;

                if (r == null || r.accessToken == null || r.accessToken.isEmpty()) {
                    setLoading(false);
                    toast("로그인에 실패했어요. 다시 시도해 주세요.");
                    return;
                }

                tokenStore.setAccessToken(r.accessToken);

                Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }

            @Override
            public void onError(ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false);

                String code = codeOf(error);

                // 로그인 시도 횟수 초과
                if ("LOGIN_ATTEMPTS_EXCEEDED".equals(code)
                        || Integer.valueOf(429).equals(error.httpStatus)) {
                    toast("로그인 시도가 너무 많아요. 잠시 후 다시 시도해 주세요.");
                    return;
                }

                // 이메일 또는 비밀번호 불일치
                if ("INVALID_CREDENTIALS".equals(code)
                        || Integer.valueOf(401).equals(error.httpStatus)) {
                    toast("이메일 또는 비밀번호가 올바르지 않아요.");
                    return;
                }

                // 그 외 네트워크, 서버 오류
                toast(error.userMessage);
            }

        });
    }

    private void setLoading(boolean loading) {
        loggingIn = loading;
        b.btnLogin.setEnabled(!loading);
        b.btnLogin.setAlpha(loading ? 0.5f : 1f);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}