package com.example.dessertrip.ui.settings;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.dessertrip.R;
import com.example.dessertrip.ui.auth.DeleteAccountActivity;
import com.example.dessertrip.ui.cafe.register.CafeRegisterActivity;

import androidx.appcompat.app.AlertDialog;
import com.example.dessertrip.ui.auth.StartActivity;
import com.example.dessertrip.ui.collect.DessertApplication;

/**
 * 설정 — Figma "설정". (담당: 배시온)
 * - 알림 수신 / 혜택 및 이벤트 알림: 기기에 저장만 한다 (아직 푸시 알림이 없어서, 생기면 isNotificationOn() 으로 확인)
 * - 지도 권한: 지금 위치 권한 상태를 보여주고, 누르면 기기의 앱 설정 화면을 연다
 * - 사장님 · 카페 등록 문의: Figma 에 없는 추가 항목. 카페 등록 문의 화면으로 이동
 * - 회원 탈퇴: 탈퇴 안내 화면(DeleteAccountActivity)으로 이동
 */
public class SettingsActivity extends AppCompatActivity {

    private static final String PREFS = "dessertrip_settings";
    private static final String KEY_NOTIFY = "notify_on";
    private static final String KEY_MARKETING = "marketing_on";

    private TextView locationState;

    /** 알림 수신을 켜 두었는지 (기본: 켜짐). 나중에 푸시 알림을 보낼지 정할 때 쓴다. */
    public static boolean isNotificationOn(@NonNull Context context) {
        return prefs(context).getBoolean(KEY_NOTIFY, true);
    }

    /** 혜택 및 이벤트 알림을 켜 두었는지 (기본: 꺼짐) */
    public static boolean isMarketingOn(@NonNull Context context) {
        return prefs(context).getBoolean(KEY_MARKETING, false);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.settings_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        findViewById(R.id.btn_settings_back).setOnClickListener(v -> finish());

        bindSwitch(R.id.row_settings_notify, R.id.switch_settings_notify, KEY_NOTIFY, true,
                "알림을 받을게요", "알림을 받지 않을게요");
        bindSwitch(R.id.row_settings_marketing, R.id.switch_settings_marketing, KEY_MARKETING, false,
                "혜택 및 이벤트 소식을 받을게요", "혜택 및 이벤트 소식을 받지 않을게요");

        locationState = findViewById(R.id.tv_settings_location_state);
        findViewById(R.id.card_settings_location).setOnClickListener(v -> openAppSettings());

        findViewById(R.id.card_settings_cafe_inquiry).setOnClickListener(v ->
                startActivity(new Intent(this, CafeRegisterActivity.class)));

        // 로그아웃
        findViewById(R.id.card_settings_logout).setOnClickListener(v ->
                showLogoutDialog());

        // 회원 탈퇴 → 탈퇴 안내 화면 (ui/auth/DeleteAccountActivity: 삭제되는 정보 확인 후 탈퇴)
        findViewById(R.id.card_settings_withdraw).setOnClickListener(v ->
                startActivity(new Intent(this, DeleteAccountActivity.class)));

        ((TextView) findViewById(R.id.tv_settings_version)).setText("디저트립  ·  버전 " + versionName());
    }

    @Override
    protected void onResume() {
        super.onResume();
        bindLocationState();   // 기기 설정에서 권한을 바꾸고 돌아와도 바로 반영
    }

    /** 토글: 줄 어디를 눌러도 켜고 끌 수 있게 하고, 바뀌면 저장한다 */
    private void bindSwitch(int rowId, int switchId, String key, boolean defaultOn, String onText, String offText) {
        SwitchCompat toggle = findViewById(switchId);
        toggle.setChecked(prefs(this).getBoolean(key, defaultOn));
        toggle.setOnCheckedChangeListener((button, checked) -> {
            prefs(this).edit().putBoolean(key, checked).apply();
            Toast.makeText(this, checked ? onText : offText, Toast.LENGTH_SHORT).show();
        });
        findViewById(rowId).setOnClickListener(v -> toggle.toggle());
    }

    private void bindLocationState() {
        boolean fine = granted(Manifest.permission.ACCESS_FINE_LOCATION);
        boolean coarse = granted(Manifest.permission.ACCESS_COARSE_LOCATION);
        if (fine || coarse) {
            locationState.setText(fine ? "앱 사용 중 허용" : "대략적인 위치만 허용");
            locationState.setBackgroundResource(R.drawable.bg_settings_badge_on);
            locationState.setTextColor(ContextCompat.getColor(this, R.color.primary));
        } else {
            locationState.setText("허용 안 함");
            locationState.setBackgroundResource(R.drawable.bg_settings_badge_off);
            locationState.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    private boolean granted(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    /** 기기의 "앱 정보" 화면 (권한 변경) */
    private void openAppSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null));
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "기기 설정을 열 수 없어요.", Toast.LENGTH_SHORT).show();
        }
    }

    private String versionName() {
        try {
            PackageInfo info = getPackageManager()
                    .getPackageInfo(getPackageName(), 0);
            return info.versionName == null ? "" : info.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    // 로그아웃 확인 팝업
    private void showLogoutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("로그아웃")
                .setMessage("로그아웃 하시겠어요?")
                .setNegativeButton("취소", null)
                .setPositiveButton("로그아웃", (dialog, which) -> logout())
                .show();
    }

    // 로그아웃 처리
    private void logout() {
        // 저장된 JWT 토큰 삭제
        DessertApplication.container(this).tokenStore.clear();

        // 시작 화면으로 이동
        Intent intent = new Intent(this, StartActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        startActivity(intent);
        finish();
    }
}
