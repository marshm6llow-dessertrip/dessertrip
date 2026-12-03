package com.example.dessertrip;

import android.widget.Toast;
import android.content.Intent;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.dessertrip.databinding.SheetRecordMenuBinding;
import com.example.dessertrip.ui.archive.collect.ArchiveFragment;
import com.example.dessertrip.ui.community.CommunityFragment;
import com.example.dessertrip.ui.community.PostWriteActivity;
import com.example.dessertrip.ui.explore.ExploreFragment;
import com.example.dessertrip.ui.my.MyFragment;
import com.example.dessertrip.ui.record.RecordActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import com.example.dessertrip.ui.auth.LoginActivity;
import com.example.dessertrip.ui.collect.AppContainer;
import com.example.dessertrip.ui.collect.DessertApplication;

public class MainActivity extends AppCompatActivity {
    private BottomNavigationView bottomNav;
    private ActivityResultLauncher<Intent> recordLauncher;
    private AppContainer container;
    private boolean sessionExpiredHandled = false;

    /** 가운데 + 버튼: "디저트 스티커 생성" / "커뮤니티 게시글 작성" 선택 시트 */
    private void showRecordMenu() {
        final BottomSheetDialog dialog = new BottomSheetDialog(this);
        SheetRecordMenuBinding m = SheetRecordMenuBinding.inflate(getLayoutInflater());
        dialog.setContentView(m.getRoot());
        m.stickerOption.setOnClickListener(v -> {
            dialog.dismiss();
            recordLauncher.launch(new Intent(this, RecordActivity.class));
        });
        m.postOption.setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(this, PostWriteActivity.class));
        });
        dialog.show();
    }

    /** 기록 플로우가 끝나면 도감 탭을 (새로 불러와서) 보여 준다. */
    private void showArchive() {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, new ArchiveFragment()).commit();
        bottomNav.getMenu().findItem(R.id.nav_archive).setChecked(true);
    }

    /** 토큰 만료 등으로 401이 오면: 토큰 삭제 후 로그인 화면으로 이동 */
    private void handleSessionExpired() {
        if (sessionExpiredHandled) return;
        sessionExpiredHandled = true;

        container.tokenStore.clear();
        Toast.makeText(this, "로그인이 만료됐어요. 다시 로그인해 주세요.", Toast.LENGTH_SHORT).show();

        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String token = DessertApplication.container(this).tokenStore.getAccessToken();
        if (token == null || token.isEmpty()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        container = DessertApplication.container(this);
        container.sessionEvents.getUnauthorized().observe(this, event -> {
            if (event != null && event.getContentIfNotHandled() != null) {
                handleSessionExpired();
            }
        });

        BottomNavigationView nav = findViewById(R.id.bottom_nav);
        bottomNav = nav;
        recordLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (r.getResultCode() == RESULT_OK) showArchive();
        });
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_record) {
                showRecordMenu();
                return false;
            }
            Fragment f;
            if (id == R.id.nav_explore) f = new ExploreFragment();
            else if (id == R.id.nav_archive) f = new ArchiveFragment();
            else if (id == R.id.nav_community) f = new CommunityFragment();
            else f = new MyFragment();
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, f).commit();
            return true;
        });

        if (savedInstanceState == null) nav.setSelectedItemId(R.id.nav_explore);
    }
}