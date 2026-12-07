package com.example.dessertrip.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import com.example.dessertrip.databinding.ActivityDeleteAccountBinding;
import com.example.dessertrip.ui.auth.data.DeleteAccountRequest;
import com.example.dessertrip.ui.auth.data.AuthDtos.MessageResponse;
import com.example.dessertrip.ui.auth.data.AuthRepository;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;
import com.example.dessertrip.ui.collect.core.network.TokenStore;

public class DeleteAccountActivity extends AppCompatActivity {

    // 탈퇴 사유 코드는 서버와 미확정. LOW_USAGE만 명세서에 제안된 값이고 나머지 둘은 임시 이름
    private static final String REASON_LOW_USAGE = "LOW_USAGE";
    private static final String REASON_LACK_OF_CAFE_MENU = "LACK_OF_CAFE_MENU";
    private static final String REASON_OTHER = "OTHER";

    private ActivityDeleteAccountBinding b;
    private AuthRepository authRepository;
    private TokenStore tokenStore;
    private boolean deleting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityDeleteAccountBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        authRepository = DessertApplication.container(this).authRepository;
        tokenStore = DessertApplication.container(this).tokenStore;

        b.btnBack.setOnClickListener(v -> finish());
        b.btnStay.setOnClickListener(v -> finish());

        // 안내 사항에 동의해야 탈퇴 버튼이 켜진다
        b.btnDelete.setEnabled(false);
        b.cbAgree.setOnCheckedChangeListener((cb, checked) ->
                b.btnDelete.setEnabled(checked && !deleting));
        b.btnDelete.setOnClickListener(v -> deleteAccount());

        loadSummary();
    }

    /** 지워질 활동 요약: 내 프로필 API(GET /api/v1/users/me/profile)의 닉네임·스티커·기록·친구 수 (담당: 배시온) */
    private void loadSummary() {
        DessertApplication.container(this).repository.getProfile(
                new ApiCallback<com.example.dessertrip.ui.collect.data.ProfileDto>() {
                    @Override
                    public void onSuccess(com.example.dessertrip.ui.collect.data.ProfileDto p) {
                        if (isFinishing() || isDestroyed() || p == null) return;
                        String name = p.userName == null || p.userName.trim().isEmpty() ? "회원" : p.userName;
                        onSummaryLoaded(name, p.stickerCount, p.recordCount, p.friendCount);
                    }

                    @Override
                    public void onError(ApiError error) {
                        // 요약을 못 불러와도 탈퇴는 할 수 있게 둔다 (숫자 자리는 '-')
                        if (isFinishing() || isDestroyed()) return;
                        b.tvStickerCount.setText("-");
                        b.tvRecordCount.setText("-");
                        b.tvFriendCount.setText("-");
                    }
                });
    }

    private void onSummaryLoaded(String nickname, int stickers, int records, int friends) {
        b.tvDesc.setText("탈퇴하면 " + nickname + "님의 계정과 활동 정보가 삭제돼요.");
        b.tvStickerCount.setText(String.valueOf(stickers));
        b.tvRecordCount.setText(String.valueOf(records));
        b.tvFriendCount.setText(String.valueOf(friends));
    }

    // 탈퇴 사유는 선택 사항이라 고르지 않았으면 null
    private String selectedReasonCode() {
        int id = b.rgReason.getCheckedRadioButtonId();
        if (id == b.rbReasonRare.getId()) return REASON_LOW_USAGE;
        if (id == b.rbReasonLack.getId()) return REASON_LACK_OF_CAFE_MENU;
        if (id == b.rbReasonEtc.getId()) return REASON_OTHER;
        return null;
    }

    private void deleteAccount() {
        if (deleting || !b.cbAgree.isChecked()) return;

        deleting = true;
        b.btnDelete.setEnabled(false);
        b.cbAgree.setEnabled(false);

        DeleteAccountRequest request =
                new DeleteAccountRequest(
                        b.cbAgree.isChecked(),
                        selectedReasonCode()
                );

        authRepository.deleteAccount(request,
                new ApiCallback<MessageResponse>() {
                    @Override
                    public void onSuccess(MessageResponse response) {
                        tokenStore.clear();

                        if (isFinishing() || isDestroyed()) return;

                        deleting = false;
                        onDeleteSuccess();
                    }

                    @Override
                    public void onError(ApiError error) {
                        if (isFinishing() || isDestroyed()) return;

                        deleting = false;
                        b.cbAgree.setEnabled(true);

                        if (Integer.valueOf(401).equals(error.httpStatus)) {
                            onDeleteFail("로그인이 만료됐어요. 다시 로그인해 주세요.");
                            return;
                        }

                        onDeleteFail(error.userMessage);
                    }
                });
    }

    private void onDeleteSuccess() {
        Toast.makeText(this,
                "회원 탈퇴가 완료되었어요",
                Toast.LENGTH_SHORT).show();

        Intent intent = new Intent(this, StartActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void onDeleteFail(String message) {
        b.btnDelete.setEnabled(b.cbAgree.isChecked());
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
