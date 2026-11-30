package com.example.dessertrip.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.dessertrip.R;
import com.example.dessertrip.databinding.ActivityResetPasswordBinding;

import java.util.Locale;

public class ResetPasswordActivity extends AppCompatActivity {

    private static final long CODE_VALID_MS = 3 * 60 * 1000L; // 인증번호 유효시간 (서버와 맞추기)
    private static final String HELP_DEFAULT = "메일이 오지 않나요? 스팸함을 확인하거나 재전송해 주세요.";
    private static final int COLOR_NORMAL = 0xFF8A7D73;
    private static final int COLOR_ERROR = 0xFFD64545;
    private static final int COLOR_SUCCESS = 0xFF4F9D69;

    private ActivityResetPasswordBinding b;
    private CountDownTimer timer;
    private boolean codeSent = false;
    private boolean expired = false;
    private boolean verified = false;
    private String resetToken; // 인증 성공 때 서버가 주는 토큰

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityResetPasswordBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.btnBack.setOnClickListener(v -> finish());
        b.btnRequestCode.setOnClickListener(v -> requestCode());
        b.btnVerify.setOnClickListener(v -> verifyCode());
        b.btnChange.setOnClickListener(v -> changePassword());
        b.ivPwToggle.setOnClickListener(v -> togglePassword(b.etPassword, b.ivPwToggle));
        b.ivConfirmToggle.setOnClickListener(v -> togglePassword(b.etPasswordConfirm, b.ivConfirmToggle));

        // 인증 요청 후 이메일을 고치면 처음 상태로 되돌리기
        b.etEmail.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int bf, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (codeSent && !verified) resetCodeState();
            }
        });
    }

    // 인증번호 요청
    private void requestCode() {
        String email = b.etEmail.getText().toString().trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.etEmail.setError("이메일 형식을 확인해 주세요");
            b.etEmail.requestFocus();
            return;
        }
        // TODO: 서버에 인증번호 발송 요청. 성공하면 onCodeSent() 호출,
        //       요청이 너무 잦아 거절되면 "잠시 후 다시 요청해 주세요" 토스트
        onCodeSent();
    }

    private void onCodeSent() {
        codeSent = true;
        expired = false;
        b.btnRequestCode.setText("재전송");
        b.etCode.setText("");
        setHelp("인증번호를 보냈어요. 메일을 확인해 주세요.", COLOR_NORMAL);
        startTimer();
        b.etCode.requestFocus();
    }

    private void startTimer() {
        if (timer != null) timer.cancel();
        expired = false;
        b.tvTimer.setVisibility(View.VISIBLE);
        timer = new CountDownTimer(CODE_VALID_MS, 1_000) {
            @Override
            public void onTick(long ms) {
                long s = (ms + 999) / 1000;
                b.tvTimer.setText(String.format(Locale.KOREA, "%02d:%02d", s / 60, s % 60));
            }

            @Override
            public void onFinish() {
                expired = true;
                b.tvTimer.setText("00:00");
                setHelp("인증 시간이 지났어요. 재전송해 주세요.", COLOR_ERROR);
            }
        }.start();
    }

    // 인증번호 확인
    private void verifyCode() {
        if (!codeSent) {
            setHelp("먼저 인증 요청을 해 주세요.", COLOR_ERROR);
            return;
        }
        if (expired) {
            setHelp("인증 시간이 지났어요. 재전송해 주세요.", COLOR_ERROR);
            return;
        }
        String code = b.etCode.getText().toString().trim();
        if (code.length() != 6) {
            setHelp("인증번호 6자리를 입력해 주세요.", COLOR_ERROR);
            b.etCode.requestFocus();
            return;
        }
        // TODO: 서버에 인증번호 확인 요청
        //       성공 -> onVerifySuccess(응답의 reset_token)
        //       실패 -> onVerifyFail(상황에 맞는 메시지)
        // 임시로 123456이면 성공, 아니면 실패
        if (code.equals("123456")) {
            onVerifySuccess("temp-reset-token");
        } else {
            onVerifyFail("인증번호가 일치하지 않아요.");
        }
    }

    private void onVerifySuccess(String token) {
        verified = true;
        resetToken = token;
        if (timer != null) timer.cancel();
        b.tvTimer.setVisibility(View.INVISIBLE);
        b.etEmail.setEnabled(false);
        b.etCode.setEnabled(false);
        b.btnRequestCode.setEnabled(false);
        b.btnVerify.setEnabled(false);
        b.btnVerify.setText("인증 완료");
        setHelp("이메일 인증이 완료되었어요.", COLOR_SUCCESS);
    }

    private void onVerifyFail(String message) {
        setHelp(message, COLOR_ERROR);
        b.etCode.requestFocus();
        b.etCode.selectAll();
    }

    // 비밀번호 변경
    private void changePassword() {
        if (!verified || resetToken == null) {
            Toast.makeText(this, "이메일 인증을 먼저 완료해 주세요", Toast.LENGTH_SHORT).show();
            return;
        }
        String pw = b.etPassword.getText().toString();
        String confirm = b.etPasswordConfirm.getText().toString();

        if (!pw.matches("^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$")) {
            b.etPassword.setError("영문, 숫자, 특수문자를 포함한 8자 이상이에요");
            b.etPassword.requestFocus();
            return;
        }
        if (!pw.equals(confirm)) {
            b.etPasswordConfirm.setError("비밀번호가 일치하지 않아요");
            b.etPasswordConfirm.requestFocus();
            return;
        }
        // TODO: 서버에 비밀번호 변경 요청 (reset_token = resetToken, new_password = pw)
        //       성공 -> 아래 이동
        //       토큰 만료/무효 -> resetCodeState() 후 "인증이 만료됐어요. 다시 인증해 주세요" 토스트
        startActivity(new Intent(this, ResetCompleteActivity.class));
        finish();
    }

    // 공통
    private void resetCodeState() {
        if (timer != null) timer.cancel();
        codeSent = false;
        expired = false;
        verified = false;
        resetToken = null;
        b.tvTimer.setVisibility(View.INVISIBLE);
        b.etEmail.setEnabled(true);
        b.etCode.setEnabled(true);
        b.etCode.setText("");
        b.btnRequestCode.setEnabled(true);
        b.btnRequestCode.setText("인증 요청");
        b.btnVerify.setEnabled(true);
        b.btnVerify.setText("인증 확인");
        setHelp(HELP_DEFAULT, COLOR_NORMAL);
    }

    private void setHelp(String text, int color) {
        b.tvCodeHelp.setText(text);
        b.tvCodeHelp.setTextColor(color);
    }

    private void togglePassword(EditText et, ImageView icon) {
        boolean hidden = (et.getInputType() & InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0;
        if (hidden) {
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            icon.setImageResource(R.drawable.ic_visibility);
        } else {
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            icon.setImageResource(R.drawable.ic_visibility_off);
        }
        et.setSelection(et.getText().length());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) timer.cancel();
    }
}