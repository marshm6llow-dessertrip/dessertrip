package com.example.dessertrip.ui.auth;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.example.dessertrip.databinding.ActivityResetCompleteBinding;

public class ResetCompleteActivity extends AppCompatActivity {

    private ActivityResetCompleteBinding b;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityResetCompleteBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.btnGoLogin.setOnClickListener(v -> goLogin());

        // 뒤로가기 -> 로그인
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goLogin();
            }
        });
    }

    private void goLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }
}