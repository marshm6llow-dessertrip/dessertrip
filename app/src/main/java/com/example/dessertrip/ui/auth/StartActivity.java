package com.example.dessertrip.ui.auth;

import android.os.Bundle;
import android.widget.Toast;
import android.content.Intent;

import androidx.appcompat.app.AppCompatActivity;

import com.example.dessertrip.MainActivity;
import com.example.dessertrip.databinding.ActivityStartBinding;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.TokenStore;

public class StartActivity extends AppCompatActivity {

    private ActivityStartBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 자동 로그인 확인
        TokenStore tokenStore =
                DessertApplication.container(this).tokenStore;

        String accessToken = tokenStore.getAccessToken();

        // 저장된 토큰이 있으면 메인 화면으로 이동
        if (accessToken != null && !accessToken.isEmpty()) {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        binding = ActivityStartBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // 로그인 연결
        binding.btnLogin.setOnClickListener(v ->
                startActivity(new Intent(this, LoginActivity.class)));

        // 비밀번호 재설정 연결
        binding.tvFindAccount.setOnClickListener(v ->
                startActivity(new Intent(this, ResetPasswordActivity.class)));

        // 회원가입 연결
        binding.tvSignUp.setOnClickListener(v ->
                startActivity(new Intent(this, SignUpActivity.class)));
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}