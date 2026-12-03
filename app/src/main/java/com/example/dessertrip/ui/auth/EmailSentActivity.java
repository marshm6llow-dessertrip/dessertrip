package com.example.dessertrip.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.dessertrip.databinding.ActivityEmailSentBinding;

public class EmailSentActivity extends AppCompatActivity {

    private static final long RESEND_COOLDOWN_MS = 60_000L;

    private ActivityEmailSentBinding b;
    private CountDownTimer timer;
    private String email;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityEmailSentBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        email = getIntent().getStringExtra("email");
        b.tvEmail.setText(email);

        b.btnBack.setOnClickListener(v -> finish());
        b.btnRetypeEmail.setOnClickListener(v -> finish());
        b.tvGoSignUp.setOnClickListener(v ->
                startActivity(new Intent(this, SignUpActivity.class)));
        b.btnResend.setOnClickListener(v -> resendCode());
        b.btnVerify.setOnClickListener(v -> verifyCode());

        // 이전 화면에서 메일을 막 보낸 상태라 들어오자마자 쿨다운 시작
        startResendCooldown();
    }

    private void resendCode() {
        // 응답 오기 전 중복 클릭 방지
        b.btnResend.setEnabled(false);

        // TODO: 서버에 인증 메일 재발송 요청
        //       성공하면 onResendSuccess()
        //       요청이 너무 잦아 거절되면 onResendFail("잠시 후 다시 요청해 주세요")
        //       그 외 실패는 onResendFail("메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요")

        // 임시: 서버 연동 전에는 바로 성공 처리. 연동 후 삭제
        onResendSuccess();
    }

    private void onResendSuccess() {
        b.etCode.setText("");
        Toast.makeText(this, "인증번호를 다시 보냈어요", Toast.LENGTH_SHORT).show();
        startResendCooldown();
    }

    private void onResendFail(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        startResendCooldown();
    }

    private void verifyCode() {
        String code = b.etCode.getText().toString().trim();
        if (code.length() != 6) {
            b.etCode.setError("인증번호 6자리를 입력해 주세요");
            b.etCode.requestFocus();
            return;
        }

        // 응답 오기 전 중복 클릭 방지
        b.btnVerify.setEnabled(false);

        // TODO: 서버에 인증번호 확인 요청 (email, code)
        //       성공하면 onVerifySuccess(서버가 주는 재설정 토큰)
        //       실패하면 onVerifyFail("상황에 맞는 메시지")

        // 임시: 서버 연동 전에는 6자리만 입력하면 통과. 연동 후 삭제
        onVerifySuccess("temp-reset-token");
    }

    private void onVerifySuccess(String resetToken) {
        b.btnVerify.setEnabled(true);
        Intent intent = new Intent(this, ResetPasswordActivity.class);
        intent.putExtra("email", email);
        intent.putExtra("reset_token", resetToken);
        startActivity(intent);
    }

    private void onVerifyFail(String message) {
        b.btnVerify.setEnabled(true);
        b.etCode.setError(message);
        b.etCode.requestFocus();
        b.etCode.selectAll();
    }

    private void startResendCooldown() {
        if (timer != null) timer.cancel();
        b.btnResend.setEnabled(false);
        timer = new CountDownTimer(RESEND_COOLDOWN_MS, 1_000) {
            @Override
            public void onTick(long ms) {
                b.tvResendHelp.setText("인증번호 재발송은 " + ((ms + 999) / 1000) + "초 후에 다시 할 수 있어요.");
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