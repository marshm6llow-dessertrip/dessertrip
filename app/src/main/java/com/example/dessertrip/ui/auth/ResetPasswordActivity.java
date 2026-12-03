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
import com.example.dessertrip.ui.auth.data.AuthDtos.MessageResponse;
import com.example.dessertrip.ui.auth.data.AuthDtos.SendCodeResponse;
import com.example.dessertrip.ui.auth.data.AuthDtos.VerifyCodeResponse;
import com.example.dessertrip.ui.auth.data.AuthRepository;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;

import java.util.Locale;

public class ResetPasswordActivity extends AppCompatActivity {

    private static final String PURPOSE = "PASSWORD_RESET";
    private static final int DEFAULT_CODE_VALID_SEC = 300;  // 서버 응답(expires_in)이 없을 때 기본값
    private static final int DEFAULT_RESEND_SEC = 60;
    private static final String HELP_DEFAULT = "메일이 오지 않나요? 스팸함을 확인하거나 재전송해 주세요.";
    private static final int COLOR_NORMAL = 0xFF8A7D73;
    private static final int COLOR_ERROR = 0xFFD64545;
    private static final int COLOR_SUCCESS = 0xFF4F9D69;

    private ActivityResetPasswordBinding b;
    private AuthRepository authRepository;
    private CountDownTimer timer;
    private CountDownTimer cooldownTimer;
    private boolean codeSent = false;
    private boolean expired = false;
    private boolean verified = false;
    private boolean cooldownRunning = false;
    private boolean sending = false;
    private boolean verifying = false;
    private boolean changing = false;
    private String resetToken;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityResetPasswordBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        authRepository = DessertApplication.container(this).authRepository;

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

    private String codeOf(ApiError e) {
        return e.code == null ? "" : e.code;
    }

    private int statusOf(ApiError e) {
        return e.httpStatus == null ? -1 : e.httpStatus;
    }

    // 인증번호 요청
    private void requestCode() {
        if (sending || cooldownRunning) return;

        String email = b.etEmail.getText().toString().trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.etEmail.setError("이메일 형식을 확인해 주세요");
            b.etEmail.requestFocus();
            return;
        }

        sending = true;
        b.btnRequestCode.setEnabled(false);

        authRepository.sendCode(email, PURPOSE, new ApiCallback<SendCodeResponse>() {
            @Override
            public void onSuccess(SendCodeResponse r) {
                if (isFinishing() || isDestroyed()) return;
                sending = false;
                onCodeSent(
                        r != null && r.expiresIn > 0 ? r.expiresIn : DEFAULT_CODE_VALID_SEC,
                        r != null && r.resendAvailableIn > 0 ? r.resendAvailableIn : DEFAULT_RESEND_SEC);
            }

            @Override
            public void onError(ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                sending = false;
                b.btnRequestCode.setEnabled(true);

                if ("RESEND_TOO_FAST".equals(codeOf(error)) || statusOf(error) == 429) {
                    Toast.makeText(ResetPasswordActivity.this,
                            "잠시 후 다시 요청해 주세요", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(ResetPasswordActivity.this,
                            error.userMessage, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void onCodeSent(int validSec, int resendSec) {
        codeSent = true;
        expired = false;
        b.etCode.setText("");
        setHelp("가입된 이메일이라면 인증번호를 보냈어요. 메일을 확인해 주세요.", COLOR_NORMAL);
        startTimer(validSec);
        startCooldown(resendSec);
        b.etCode.requestFocus();
    }

    private void startTimer(int seconds) {
        if (timer != null) timer.cancel();
        expired = false;
        b.tvTimer.setVisibility(View.VISIBLE);
        timer = new CountDownTimer(seconds * 1000L, 1_000) {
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

    // 재전송 대기 (60초)
    private void startCooldown(int seconds) {
        if (cooldownTimer != null) cooldownTimer.cancel();
        cooldownRunning = true;
        b.btnRequestCode.setEnabled(false);
        cooldownTimer = new CountDownTimer(seconds * 1000L, 1_000) {
            @Override
            public void onTick(long ms) {
                b.btnRequestCode.setText(
                        String.format(Locale.KOREA, "재전송 (%d)", (ms + 999) / 1000));
            }

            @Override
            public void onFinish() {
                cooldownRunning = false;
                b.btnRequestCode.setText("재전송");
                b.btnRequestCode.setEnabled(!verified);
            }
        }.start();
    }

    // 인증번호 확인
    private void verifyCode() {
        if (verifying) return;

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

        String email = b.etEmail.getText().toString().trim();
        verifying = true;
        b.btnVerify.setEnabled(false);

        authRepository.verifyCode(email, code, PURPOSE, new ApiCallback<VerifyCodeResponse>() {
            @Override
            public void onSuccess(VerifyCodeResponse r) {
                if (isFinishing() || isDestroyed()) return;
                verifying = false;

                if (r == null || r.verificationToken == null) {
                    b.btnVerify.setEnabled(true);
                    onVerifyFail("인증에 실패했어요. 다시 시도해 주세요.");
                    return;
                }
                onVerifySuccess(r.verificationToken);
            }

            @Override
            public void onError(ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                verifying = false;
                b.btnVerify.setEnabled(true);

                switch (codeOf(error)) {
                    case "VERIFICATION_CODE_INVALID":
                        onVerifyFail("인증번호가 일치하지 않아요.");
                        break;
                    case "VERIFICATION_CODE_EXPIRED":
                        expired = true;
                        onVerifyFail("인증 시간이 지났어요. 재전송해 주세요.");
                        break;
                    case "VERIFICATION_ATTEMPTS_EXCEEDED":
                        onVerifyFail("시도 횟수를 초과했어요. 인증번호를 다시 받아 주세요.");
                        break;
                    default:
                        onVerifyFail(error.userMessage);
                }
            }
        });
    }

    private void onVerifySuccess(String token) {
        verified = true;
        resetToken = token;
        if (timer != null) timer.cancel();
        if (cooldownTimer != null) cooldownTimer.cancel();
        cooldownRunning = false;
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
        if (changing) return;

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

        changing = true;
        b.btnChange.setEnabled(false);

        authRepository.passwordResetConfirm(resetToken, pw, new ApiCallback<MessageResponse>() {
            @Override
            public void onSuccess(MessageResponse r) {
                if (isFinishing() || isDestroyed()) return;
                changing = false;
                startActivity(new Intent(ResetPasswordActivity.this, ResetCompleteActivity.class));
                finish();
            }

            @Override
            public void onError(ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                changing = false;
                b.btnChange.setEnabled(true);

                switch (codeOf(error)) {
                    case "VERIFICATION_TOKEN_INVALID":
                        resetCodeState();
                        Toast.makeText(ResetPasswordActivity.this,
                                "인증이 만료됐어요. 다시 인증해 주세요", Toast.LENGTH_SHORT).show();
                        break;
                    case "PASSWORD_INVALID_FORMAT":
                        b.etPassword.setError("영문, 숫자, 특수문자를 포함한 8자 이상이에요");
                        b.etPassword.requestFocus();
                        break;
                    default:
                        Toast.makeText(ResetPasswordActivity.this,
                                error.userMessage, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    // 공통
    private void resetCodeState() {
        if (timer != null) timer.cancel();
        if (cooldownTimer != null) cooldownTimer.cancel();
        codeSent = false;
        expired = false;
        verified = false;
        cooldownRunning = false;
        sending = false;
        verifying = false;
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
        if (cooldownTimer != null) cooldownTimer.cancel();
    }
}