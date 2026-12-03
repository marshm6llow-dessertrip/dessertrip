package com.example.dessertrip.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.util.Patterns;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.dessertrip.R;
import com.example.dessertrip.databinding.ActivitySignupBinding;
import com.example.dessertrip.ui.auth.data.AuthDtos.AvailableResponse;
import com.example.dessertrip.ui.auth.data.AuthDtos.SendCodeResponse;
import com.example.dessertrip.ui.auth.data.AuthDtos.SignupRequest;
import com.example.dessertrip.ui.auth.data.AuthDtos.SignupResponse;
import com.example.dessertrip.ui.auth.data.AuthDtos.VerifyCodeResponse;
import com.example.dessertrip.ui.auth.data.AuthRepository;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;

import java.util.Locale;
import java.util.regex.Pattern;

public class SignUpActivity extends AppCompatActivity {

    private static final Pattern PW_PATTERN =
            Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$");

    private static final String PURPOSE = "SIGNUP";

    private static final int COLOR_HELP = 0xFF8A7D73;
    private static final int COLOR_ERROR = 0xFFD04C54;
    private static final int COLOR_SUCCESS = 0xFF4F9D69;

    private ActivitySignupBinding b;
    private AuthRepository authRepository;
    private boolean updatingChecks = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable nicknameCheck;
    private boolean nicknameOk = false;
    private int nicknameRequestId = 0;
    private boolean emailVerified = false;
    private String verificationToken = null;
    private String codeSentEmail = null;
    private boolean sendingCode = false;
    private boolean verifying = false;
    private boolean submitting = false;
    private boolean cooldownRunning = false;
    private CountDownTimer expiryTimer;      // 인증번호 유효시간(5분)
    private CountDownTimer cooldownTimer;    // 재발송 대기(60초)

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivitySignupBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        authRepository = getAuthRepository();
        b.layoutCode.setVisibility(View.VISIBLE);
        b.etCode.setEnabled(false);
        b.btnVerifyCode.setEnabled(false);

        b.btnBack.setOnClickListener(v -> finish());

        b.tvGoLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });

        // 비밀번호, 비밀번호 확인 입력 감지
        TextWatcher watcher = new SimpleWatcher(this::validateAll);
        b.etPassword.addTextChangedListener(watcher);
        b.etPasswordConfirm.addTextChangedListener(watcher);

        // 이메일 입력 감지 (인증번호를 보낸 이메일과 달라지면 인증 초기화)
        b.etEmail.addTextChangedListener(new SimpleWatcher(() -> {
            String email = b.etEmail.getText().toString().trim();
            if (codeSentEmail != null && !email.equals(codeSentEmail)) {
                resetVerification();
            }
            validateAll();
        }));

        // 인증번호 입력 감지 (6자리면 확인 버튼 활성화)
        b.etCode.addTextChangedListener(new SimpleWatcher(this::updateVerifyButton));

        b.btnSendCode.setOnClickListener(v -> sendCode());
        b.btnVerifyCode.setOnClickListener(v -> verifyCode());

        // 닉네임 입력 감지, 중복 확인
        b.etNickname.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int bf, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {

                nicknameOk = false;
                b.ivNicknameCheck.setVisibility(View.INVISIBLE);

                int requestId = ++nicknameRequestId;

                if (nicknameCheck != null) {
                    handler.removeCallbacks(nicknameCheck);
                }

                String nick = s.toString().trim();

                validateAll();

                if (nick.isEmpty()) {
                    setHelp(b.tvNicknameHelp, "", false);
                    return;
                }

                if (nick.length() < 2 || nick.length() > 10) {
                    setHelp(b.tvNicknameHelp, "2~10자로 입력해 주세요.", true);
                    return;
                }

                setHelp(b.tvNicknameHelp, "", false);

                // 입력을 멈춘 후 0.5초 뒤 중복 확인
                nicknameCheck = () -> checkNickname(nick, requestId);
                handler.postDelayed(nicknameCheck, 500);
            }
        });

        b.ivPwToggle.setOnClickListener(v ->
                togglePassword(b.etPassword, b.ivPwToggle));

        b.ivConfirmToggle.setOnClickListener(v ->
                togglePassword(b.etPasswordConfirm, b.ivConfirmToggle));

        setupAgreements();

        b.btnSubmit.setOnClickListener(v -> submitSignup());

        validateAll();
    }

    private AuthRepository getAuthRepository() {
        return DessertApplication.container(this).authRepository;
    }

    private String codeOf(ApiError e) {
        return e.code == null ? "" : e.code;
    }

    private int statusOf(ApiError e) {
        return e.httpStatus == null ? -1 : e.httpStatus;
    }

    // 이메일 인증번호, 재전송
    private void sendCode() {
        String email = b.etEmail.getText().toString().trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) return;

        sendingCode = true;
        updateSendButton();

        authRepository.sendCode(email, PURPOSE, new ApiCallback<SendCodeResponse>() {
            @Override
            public void onSuccess(SendCodeResponse r) {
                if (isFinishing() || isDestroyed()) return;
                sendingCode = false;

                codeSentEmail = email;
                b.layoutCode.setVisibility(View.VISIBLE);
                b.etCode.setText("");
                b.etCode.setEnabled(true);
                setHelp(b.tvCodeHelp, "인증번호를 보냈어요. 메일함(스팸함 포함)을 확인해 주세요.", false);
                setHelp(b.tvEmailHelp, "", false);

                startExpiryTimer(r != null && r.expiresIn > 0 ? r.expiresIn : 300);
                startCooldown(r != null && r.resendAvailableIn > 0 ? r.resendAvailableIn : 60);
                updateVerifyButton();
            }

            @Override
            public void onError(ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                sendingCode = false;

                String code = codeOf(error);
                if ("EMAIL_DUPLICATED".equals(code)) {
                    setHelp(b.tvEmailHelp, "이미 가입된 이메일이에요.", true);
                } else if ("RESEND_TOO_FAST".equals(code)) {
                    startCooldown(60);
                    toast("잠시 후 다시 시도해 주세요.");
                } else if (statusOf(error) == 429) {
                    toast("요청이 너무 많아요. 잠시 후 다시 시도해 주세요.");
                } else {
                    toast(error.userMessage);
                }
                updateSendButton();
            }
        });
    }

    // 인증번호 확인
    private void verifyCode() {
        String email = b.etEmail.getText().toString().trim();
        String code = b.etCode.getText().toString().trim();
        if (code.length() != 6 || !email.equals(codeSentEmail)) return;

        verifying = true;
        updateVerifyButton();

        authRepository.verifyCode(email, code, PURPOSE, new ApiCallback<VerifyCodeResponse>() {
            @Override
            public void onSuccess(VerifyCodeResponse r) {
                if (isFinishing() || isDestroyed()) return;
                verifying = false;

                if (r == null || r.verificationToken == null) {
                    toast("인증에 실패했어요. 다시 시도해 주세요.");
                    updateVerifyButton();
                    return;
                }

                emailVerified = true;
                verificationToken = r.verificationToken;

                cancelTimers();
                cooldownRunning = false;
                b.tvTimer.setText("");
                b.etCode.setEnabled(false);
                b.btnVerifyCode.setEnabled(false);
                b.btnSendCode.setEnabled(false);
                b.btnSendCode.setText("인증 완료");
                setHelp(b.tvCodeHelp, "이메일 인증이 완료됐어요.", false);
                b.tvCodeHelp.setTextColor(COLOR_SUCCESS);
                validateAll();
            }

            @Override
            public void onError(ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                verifying = false;

                switch (codeOf(error)) {
                    case "VERIFICATION_CODE_INVALID":
                        setHelp(b.tvCodeHelp, "인증번호가 올바르지 않아요.", true);
                        break;
                    case "VERIFICATION_CODE_EXPIRED":
                        setHelp(b.tvCodeHelp, "인증번호가 만료됐어요. 다시 받아 주세요.", true);
                        break;
                    case "VERIFICATION_ATTEMPTS_EXCEEDED":
                        setHelp(b.tvCodeHelp, "시도 횟수를 초과했어요. 인증번호를 다시 받아 주세요.", true);
                        break;
                    default:
                        setHelp(b.tvCodeHelp, error.userMessage, true);
                }
                updateVerifyButton();
            }
        });
    }

    // 이메일 변경 등으로 인증 상태를 처음으로 되돌림
    private void resetVerification() {
        emailVerified = false;
        verificationToken = null;
        codeSentEmail = null;
        sendingCode = false;
        verifying = false;
        cancelTimers();
        cooldownRunning = false;

        b.layoutCode.setVisibility(View.VISIBLE);
        b.etCode.setText("");
        b.etCode.setEnabled(false);
        b.tvTimer.setText("");
        setHelp(b.tvCodeHelp, "", false);
        b.btnSendCode.setText("인증번호 받기");
        updateSendButton();
        updateVerifyButton();
    }

    private void startExpiryTimer(int seconds) {
        if (expiryTimer != null) expiryTimer.cancel();

        b.tvTimer.setVisibility(View.VISIBLE);
        b.tvTimer.setTextColor(COLOR_ERROR);

        expiryTimer = new CountDownTimer(seconds * 1000L, 1000) {
            @Override
            public void onTick(long ms) {
                long s = ms / 1000;
                b.tvTimer.setText(String.format(Locale.KOREA, "%02d:%02d", s / 60, s % 60));
            }

            @Override
            public void onFinish() {
                b.tvTimer.setText("00:00");
                if (!emailVerified) {
                    setHelp(b.tvCodeHelp, "인증 시간이 지났어요. 인증번호를 다시 받아 주세요.", true);
                    b.btnVerifyCode.setEnabled(false);
                    b.etCode.setEnabled(false);
                }
            }
        }.start();
    }

    private void startCooldown(int seconds) {
        if (cooldownTimer != null) cooldownTimer.cancel();
        cooldownRunning = true;
        updateSendButton();
        cooldownTimer = new CountDownTimer(seconds * 1000L, 1000) {
            @Override
            public void onTick(long ms) {
                b.btnSendCode.setText(
                        String.format(Locale.KOREA, "재전송 (%d)", ms / 1000));
            }

            @Override
            public void onFinish() {
                cooldownRunning = false;
                b.btnSendCode.setText("재전송");
                updateSendButton();
            }
        }.start();
    }

    private void cancelTimers() {
        if (expiryTimer != null) expiryTimer.cancel();
        if (cooldownTimer != null) cooldownTimer.cancel();
    }

    private void updateSendButton() {
        String email = b.etEmail.getText().toString().trim();
        boolean emailOk = Patterns.EMAIL_ADDRESS.matcher(email).matches();
        boolean enabled = emailOk && !emailVerified && !sendingCode && !cooldownRunning;
        b.btnSendCode.setEnabled(enabled);
        b.btnSendCode.setAlpha(enabled || emailVerified ? 1f : 0.5f);
    }

    private void updateVerifyButton() {
        boolean enabled = !emailVerified && !verifying
                && b.etCode.isEnabled()
                && codeSentEmail != null
                && b.etCode.getText().toString().trim().length() == 6;

        b.btnVerifyCode.setEnabled(enabled);
        b.btnVerifyCode.setAlpha(enabled ? 1f : 0.5f);
    }

    // 회원가입

    private void submitSignup() {
        if (submitting || !emailVerified || verificationToken == null) return;

        SignupRequest req = new SignupRequest();
        req.userEmail = b.etEmail.getText().toString().trim();
        req.userPassword = b.etPassword.getText().toString();
        req.userName = b.etNickname.getText().toString().trim();
        req.verificationToken = verificationToken;
        req.requiredTermsAgreed = b.cbTerms.isChecked();
        req.privacyPolicyAgreed = b.cbPrivacy.isChecked();
        req.ageRequirementAgreed = b.cbAge.isChecked();
        req.marketingAgreed = b.cbMarketing.isChecked();

        submitting = true;
        validateAll();

        authRepository.signup(req, new ApiCallback<SignupResponse>() {
            @Override
            public void onSuccess(SignupResponse r) {
                if (isFinishing() || isDestroyed()) return;
                submitting = false;

                toast("가입이 완료됐어요. 로그인해 주세요.");

                // 가입 성공 시 JWT는 발급되지 않으므로 로그인 화면으로 이동
                Intent intent = new Intent(SignUpActivity.this, LoginActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                finish();
            }

            @Override
            public void onError(ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                submitting = false;

                switch (codeOf(error)) {
                    case "EMAIL_DUPLICATED":
                        resetVerification();
                        setHelp(b.tvEmailHelp, "이미 가입된 이메일이에요.", true);
                        break;
                    case "NICKNAME_DUPLICATED":
                        nicknameOk = false;
                        b.ivNicknameCheck.setVisibility(View.INVISIBLE);
                        setHelp(b.tvNicknameHelp, "이미 사용 중인 닉네임이에요.", true);
                        break;
                    case "VERIFICATION_TOKEN_INVALID":
                        resetVerification();
                        toast("이메일 인증이 만료됐어요. 다시 인증해 주세요.");
                        break;
                    case "PASSWORD_INVALID_FORMAT":
                        setHelp(b.tvPwHelp, "영문, 숫자, 특수문자를 포함한 8자 이상이에요.", true);
                        break;
                    default:
                        toast(error.userMessage);
                }
                validateAll();
            }
        });
    }

    // 닉네임 중복 확인

    private void checkNickname(String nick, int requestId) {
        authRepository.checkNickname(nick, new ApiCallback<AvailableResponse>() {
            @Override
            public void onSuccess(AvailableResponse r) {
                onNicknameChecked(nick, requestId, r != null && r.available);
            }

            @Override
            public void onError(ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                if (requestId != nicknameRequestId) return;
                nicknameOk = false;
                setHelp(b.tvNicknameHelp,
                        statusOf(error) == 429
                                ? "잠시 후 다시 시도해 주세요."
                                : "닉네임 확인에 실패했어요. 다시 입력해 주세요.",
                        true);
                validateAll();
            }
        });
    }

    private void onNicknameChecked(String nick, int requestId, boolean available) {
        if (isFinishing() || isDestroyed()) return;

        String currentNick = b.etNickname.getText().toString().trim();
        if (requestId != nicknameRequestId || !currentNick.equals(nick)) return;

        nicknameOk = available;
        b.ivNicknameCheck.setVisibility(available ? View.VISIBLE : View.INVISIBLE);
        b.tvNicknameHelp.setVisibility(View.VISIBLE);
        b.tvNicknameHelp.setText(available
                ? "사용할 수 있는 닉네임이에요."
                : "이미 사용 중인 닉네임이에요.");
        b.tvNicknameHelp.setTextColor(available ? COLOR_SUCCESS : COLOR_ERROR);
        validateAll();
    }

    private void togglePassword(EditText et, ImageView icon) {
        boolean visible = et.getTransformationMethod()
                instanceof HideReturnsTransformationMethod;

        et.setTransformationMethod(visible
                ? PasswordTransformationMethod.getInstance()
                : HideReturnsTransformationMethod.getInstance());

        et.setSelection(et.getText().length());

        icon.setImageResource(visible
                ? R.drawable.ic_visibility_off
                : R.drawable.ic_visibility);
    }

    private void setupAgreements() {
        final CheckBox[] items = {b.cbAge, b.cbTerms, b.cbPrivacy, b.cbMarketing};

        b.cbAll.setOnCheckedChangeListener((btn, checked) -> {
            if (updatingChecks) return;
            updatingChecks = true;
            for (CheckBox cb : items) cb.setChecked(checked);
            updatingChecks = false;
            validateAll();
        });

        for (CheckBox cb : items) {
            cb.setOnCheckedChangeListener((btn, checked) -> {
                if (updatingChecks) return;
                boolean all = true;
                for (CheckBox c : items) all &= c.isChecked();
                updatingChecks = true;
                b.cbAll.setChecked(all);
                updatingChecks = false;
                validateAll();
            });
        }
    }

    private void validateAll() {
        String email = b.etEmail.getText().toString().trim();
        String nick = b.etNickname.getText().toString().trim();
        String pw = b.etPassword.getText().toString();
        String confirm = b.etPasswordConfirm.getText().toString();

        boolean emailOk = Patterns.EMAIL_ADDRESS.matcher(email).matches();

        b.ivEmailCheck.setVisibility(
                emailOk && emailVerified ? View.VISIBLE : View.INVISIBLE);

        setHelp(b.tvEmailHelp,
                email.isEmpty() || emailOk ? "" : "이메일 형식을 확인해 주세요.",
                !email.isEmpty() && !emailOk);

        boolean nickOk = nick.length() >= 2 && nick.length() <= 10 && nicknameOk;

        boolean pwOk = PW_PATTERN.matcher(pw).matches();

        setHelp(b.tvPwHelp,
                "영문, 숫자, 특수문자를 포함한 8자 이상이에요.",
                !pw.isEmpty() && !pwOk);

        boolean confirmMatch = !confirm.isEmpty() && pw.equals(confirm);
        boolean confirmOk = pwOk && confirmMatch;

        b.ivConfirmCheck.setVisibility(confirmMatch ? View.VISIBLE : View.INVISIBLE);

        setHelp(b.tvConfirmHelp,
                !confirm.isEmpty() && !confirmMatch ? "비밀번호가 일치하지 않아요." : "",
                !confirm.isEmpty() && !confirmMatch);

        boolean requiredOk = b.cbAge.isChecked()
                && b.cbTerms.isChecked()
                && b.cbPrivacy.isChecked();

        // 이메일 인증 완료(emailVerified)도 가입 조건에 포함
        boolean enabled = emailOk && emailVerified && nickOk && pwOk
                && confirmOk && requiredOk && !submitting;

        b.btnSubmit.setEnabled(enabled);
        b.btnSubmit.setAlpha(enabled ? 1f : 0.5f);

        updateSendButton();
    }

    private void setHelp(TextView tv, String text, boolean error) {
        tv.setText(text);
        tv.setVisibility(text == null || text.isEmpty() ? View.GONE : View.VISIBLE);
        tv.setTextColor(error ? COLOR_ERROR : COLOR_HELP);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        if (nicknameCheck != null) handler.removeCallbacks(nicknameCheck);
        cancelTimers();
        super.onDestroy();
    }

    // afterTextChanged만 필요한 TextWatcher 축약
    private static class SimpleWatcher implements TextWatcher {
        private final Runnable action;

        SimpleWatcher(Runnable action) {
            this.action = action;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int st, int c, int a) {
        }

        @Override
        public void onTextChanged(CharSequence s, int st, int b, int c) {
        }

        @Override
        public void afterTextChanged(Editable s) {
            action.run();
        }
    }
}