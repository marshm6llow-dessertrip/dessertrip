package com.example.dessertrip.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;

import androidx.appcompat.app.AppCompatActivity;

import com.example.dessertrip.databinding.ActivityEmailSentBinding;

public class EmailSentActivity extends AppCompatActivity {

    private ActivityEmailSentBinding b;
    private CountDownTimer timer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityEmailSentBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.tvEmail.setText(getIntent().getStringExtra("email"));

        b.btnBack.setOnClickListener(v -> finish());
        b.btnRetypeEmail.setOnClickListener(v -> finish());
        b.tvGoSignUp.setOnClickListener(v ->
                startActivity(new Intent(this, SignUpActivity.class)));

        b.btnResend.setOnClickListener(v -> {
            // TODO: 서버에 인증 메일 재발송 요청
            startResendCooldown();
        });

        // 임시: 서버 연동 전 재설정 화면 확인용. 이메일 박스를 누르면 이동. 연동 후 삭제
        b.btnVerify.setOnClickListener(v -> {
            String code = b.etCode.getText().toString().trim();
            if (code.length() != 6) {
                b.etCode.setError("인증번호 6자리를 입력해 주세요");
                b.etCode.requestFocus();
                return;
            }
            // TODO: 서버에 인증번호 확인 요청. 성공하면 서버가 주는 재설정 토큰을 같이 넘기기
            // 임시: 서버 연동 전에는 6자리만 입력하면 통과
            Intent intent = new Intent(this, ResetPasswordActivity.class);
            intent.putExtra("email", getIntent().getStringExtra("email"));
            startActivity(intent);
        });
        startResendCooldown();
    }

    private void startResendCooldown() {
        if (timer != null) timer.cancel();
        b.btnResend.setEnabled(false);
        timer = new CountDownTimer(60_000, 1_000) {
            @Override
            public void onTick(long ms) {
                b.tvResendHelp.setText("인증번호 재발송은 " + (ms / 1000) + "초 후에 다시 할 수 있어요.");
            }

            @Override
            public void onFinish() {
                b.btnResend.setEnabled(true);
                b.tvResendHelp.setText("인증번호가 오지 않으면 다시 요청해 주세요.");
            }
        }.start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) timer.cancel();
    }
}