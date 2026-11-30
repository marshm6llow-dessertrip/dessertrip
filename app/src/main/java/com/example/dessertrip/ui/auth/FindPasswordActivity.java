package com.example.dessertrip.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;

import androidx.appcompat.app.AppCompatActivity;

import com.example.dessertrip.databinding.ActivityFindPasswordBinding;

public class FindPasswordActivity extends AppCompatActivity {

    private ActivityFindPasswordBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityFindPasswordBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.btnBack.setOnClickListener(v -> finish());
        b.tvBackToLogin.setOnClickListener(v -> finish());

        b.btnSend.setOnClickListener(v -> {
            String email = b.etEmail.getText().toString().trim();
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                b.etEmail.setError("이메일 형식을 확인해 주세요");
                b.etEmail.requestFocus();
                return;
            }
            // TODO: 서버에 인증 메일 발송 요청
            Intent intent = new Intent(this, EmailSentActivity.class);
            intent.putExtra("email", email);
            startActivity(intent);
        });
    }
}