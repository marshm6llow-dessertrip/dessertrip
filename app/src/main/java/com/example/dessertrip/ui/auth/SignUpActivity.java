
package com.example.dessertrip.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.util.Patterns;
import android.view.View;
import android.widget.CheckBox;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.dessertrip.MainActivity;
import com.example.dessertrip.R;
import com.example.dessertrip.databinding.ActivitySignupBinding;

import java.util.regex.Pattern;

public class SignUpActivity extends AppCompatActivity {

    private static final Pattern PW_PATTERN =
            Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$");

    private static final int COLOR_HELP = 0xFF8A7D73;
    private static final int COLOR_ERROR = 0xFFD04C54;
    private static final int COLOR_SUCCESS = 0xFF4F9D69;

    private ActivitySignupBinding b;
    private boolean updatingChecks = false;

    // 닉네임 중복 확인 관련 변수
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable nicknameCheck;
    private boolean nicknameOk = false;
    private int nicknameRequestId = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivitySignupBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.btnBack.setOnClickListener(v -> finish());

        b.tvGoLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });

        // 이메일, 비밀번호, 비밀번호 확인 입력 감지
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b2, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                validateAll();
            }
        };

        b.etEmail.addTextChangedListener(watcher);
        b.etPassword.addTextChangedListener(watcher);
        b.etPasswordConfirm.addTextChangedListener(watcher);

        // 닉네임 입력 감지 및 중복 확인
        b.etNickname.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int bf, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {

                // 기존 중복 확인 결과 초기화
                nicknameOk = false;
                b.ivNicknameCheck.setVisibility(View.INVISIBLE);

                // 이전 요청 결과 무효화
                int requestId = ++nicknameRequestId;

                // 이전에 예약된 중복 확인 요청 취소
                if (nicknameCheck != null) {
                    handler.removeCallbacks(nicknameCheck);
                }

                String nick = s.toString().trim();

                validateAll();

                // 닉네임이 비어 있는 경우
                if (nick.isEmpty()) {
                    setHelp(b.tvNicknameHelp, "", false);
                    return;
                }

                // 닉네임 길이 검사
                if (nick.length() < 2 || nick.length() > 10) {
                    setHelp(b.tvNicknameHelp,
                            "2~10자로 입력해 주세요.", true);
                    return;
                }

                setHelp(b.tvNicknameHelp, "", false);

                // 입력을 멈춘 후 0.5초 뒤 중복 확인
                nicknameCheck = () -> checkNickname(nick, requestId);
                handler.postDelayed(nicknameCheck, 500);
            }
        });

        // 비밀번호 표시 및 숨기기
        b.ivPwToggle.setOnClickListener(v ->
                togglePassword(b.etPassword, b.ivPwToggle));

        b.ivConfirmToggle.setOnClickListener(v ->
                togglePassword(b.etPasswordConfirm, b.ivConfirmToggle));

        setupAgreements();

        // 회원가입 버튼
        b.btnSubmit.setOnClickListener(v -> {

            // TODO: 서버 회원가입 요청
            // 실제 서버 회원가입 성공 시 아래 코드 실행

            Toast.makeText(this,
                    "가입을 환영해요!", Toast.LENGTH_SHORT).show();

            Intent intent = new Intent(this, MainActivity.class);

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);

            startActivity(intent);
        });

        // 초기 회원가입 버튼 상태 설정
        validateAll();
    }

    // 닉네임 중복 확인 요청
    private void checkNickname(String nick, int requestId) {

        // TODO: 서버에 닉네임 중복 확인 요청

        // 사용 가능한 닉네임인 경우
        // onNicknameChecked(nick, requestId, true);

        // 이미 사용 중인 닉네임인 경우
        // onNicknameChecked(nick, requestId, false);

        // 서버 연결 전 UI 테스트용
        // onNicknameChecked(nick, requestId, true);
    }

    // 닉네임 중복 확인 결과 처리
    private void onNicknameChecked(
            String nick, int requestId, boolean available) {

        runOnUiThread(() -> {

            if (isFinishing() || isDestroyed()) {
                return;
            }

            String currentNick =
                    b.etNickname.getText().toString().trim();

            // 이전 닉네임에 대한 서버 응답은 무시
            if (requestId != nicknameRequestId
                    || !currentNick.equals(nick)) {
                return;
            }

            nicknameOk = available;

            b.ivNicknameCheck.setVisibility(
                    available ? View.VISIBLE : View.INVISIBLE);

            b.tvNicknameHelp.setVisibility(View.VISIBLE);

            b.tvNicknameHelp.setText(available
                    ? "사용할 수 있는 닉네임이에요."
                    : "이미 사용 중인 닉네임이에요.");

            b.tvNicknameHelp.setTextColor(
                    available ? COLOR_SUCCESS : COLOR_ERROR);

            validateAll();
        });
    }

    // 비밀번호 표시 및 숨기기
    private void togglePassword(
            android.widget.EditText et,
            android.widget.ImageView icon) {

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

    // 약관 동의
    private void setupAgreements() {

        final CheckBox[] items = {
                b.cbAge,
                b.cbTerms,
                b.cbPrivacy,
                b.cbMarketing
        };

        b.cbAll.setOnCheckedChangeListener((btn, checked) -> {

            if (updatingChecks) return;

            updatingChecks = true;

            for (CheckBox cb : items) {
                cb.setChecked(checked);
            }

            updatingChecks = false;

            validateAll();
        });

        for (CheckBox cb : items) {

            cb.setOnCheckedChangeListener((btn, checked) -> {

                if (updatingChecks) return;

                boolean all = true;

                for (CheckBox c : items) {
                    all &= c.isChecked();
                }

                updatingChecks = true;
                b.cbAll.setChecked(all);
                updatingChecks = false;

                validateAll();
            });
        }
    }

    // 전체 회원가입 입력값 검사
    private void validateAll() {

        String email = b.etEmail.getText().toString().trim();
        String nick = b.etNickname.getText().toString().trim();
        String pw = b.etPassword.getText().toString();
        String confirm = b.etPasswordConfirm.getText().toString();

        // 이메일 형식 확인
        boolean emailOk =
                Patterns.EMAIL_ADDRESS.matcher(email).matches();

        b.ivEmailCheck.setVisibility(
                emailOk ? View.VISIBLE : View.INVISIBLE);

        setHelp(b.tvEmailHelp,
                email.isEmpty() || emailOk
                        ? "" : "이메일 형식을 확인해 주세요.",
                !email.isEmpty() && !emailOk);

        // 닉네임 길이 및 중복 확인 결과 검사
        boolean nickOk =
                nick.length() >= 2
                        && nick.length() <= 10
                        && nicknameOk;

        // 비밀번호 형식 확인
        boolean pwOk = PW_PATTERN.matcher(pw).matches();

        setHelp(b.tvPwHelp,
                "영문, 숫자, 특수문자를 포함한 8자 이상이에요.",
                !pw.isEmpty() && !pwOk);

        // 비밀번호 일치 확인
        boolean confirmMatch =
                !confirm.isEmpty() && pw.equals(confirm);

        boolean confirmOk = pwOk && confirmMatch;

        b.ivConfirmCheck.setVisibility(
                confirmMatch ? View.VISIBLE : View.INVISIBLE);

        setHelp(b.tvConfirmHelp,
                !confirm.isEmpty() && !confirmMatch
                        ? "비밀번호가 일치하지 않아요." : "",
                !confirm.isEmpty() && !confirmMatch);

        // 필수 약관 동의 확인
        boolean requiredOk =
                b.cbAge.isChecked()
                        && b.cbTerms.isChecked()
                        && b.cbPrivacy.isChecked();

        // 모든 조건 충족 시 회원가입 버튼 활성화
        boolean enabled =
                emailOk && nickOk && pwOk
                        && confirmOk && requiredOk;

        b.btnSubmit.setEnabled(enabled);
        b.btnSubmit.setAlpha(enabled ? 1f : 0.5f);
    }

    // 안내 문구 설정
    private void setHelp(
            android.widget.TextView tv,
            String text,
            boolean error) {

        tv.setText(text);

        tv.setVisibility(
                text.isEmpty() ? View.GONE : View.VISIBLE);

        tv.setTextColor(
                error ? COLOR_ERROR : COLOR_HELP);
    }

    // 화면 종료 시 예약된 닉네임 확인 요청 제거
    @Override
    protected void onDestroy() {

        if (nicknameCheck != null) {
            handler.removeCallbacks(nicknameCheck);
        }

        super.onDestroy();
    }
}
