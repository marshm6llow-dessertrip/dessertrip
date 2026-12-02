package com.example.dessertrip.ui.friend;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.dessertrip.R;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;
import com.example.dessertrip.ui.friend.data.FriendDeleteResponse;
import com.example.dessertrip.ui.friend.data.FriendListDto;
import com.example.dessertrip.ui.friend.data.FriendRepository;

import retrofit2.Call;

public class FriendListActivity extends AppCompatActivity {

    private static final long SEARCH_DELAY_MS = 300;

    private EditText etSearch;
    private TextView tvCount;
    private TextView tvStatus;
    private LinearLayout friendList;
    private View btnAdd;

    private FriendRepository friendRepository;

    private Call<FriendListDto> friendsCall;
    private Call<FriendDeleteResponse> deleteCall;

    private final Handler searchHandler =
            new Handler(Looper.getMainLooper());

    private Runnable searchRunnable;
    private int searchVersion = 0;
    private boolean deleting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_list);

        etSearch = findViewById(R.id.et_friend_list_search);
        tvCount = findViewById(R.id.tv_friend_list_count);
        tvStatus = findViewById(R.id.tv_friend_list_status);
        friendList = findViewById(
                R.id.layout_friend_management_list
        );
        btnAdd = findViewById(R.id.btn_friend_list_add);

        friendRepository = DessertApplication.container(this)
                .friendRepository;

        findViewById(R.id.btn_friend_list_back)
                .setOnClickListener(v -> {
                    if (!deleting) finish();
                });

        btnAdd.setOnClickListener(v -> {
            if (deleting) return;

            startActivity(new Intent(
                    this,
                    FriendAddActivity.class
            ));
        });

        setupSearchListener();
    }

    // 화면 진입 및 복귀 시 최신 친구 목록 조회
    @Override
    protected void onResume() {
        super.onResume();

        if (!deleting) {
            refreshFriends();
        }
    }

    // 1. 닉네임 검색
    private void setupSearchListener() {

        etSearch.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count) {

                if (deleting) return;

                cancelFriendSearch();

                String keyword = s.toString().trim();
                int version = searchVersion;

                friendList.removeAllViews();
                tvCount.setText("검색 결과");
                showStatus("검색 중...");

                searchRunnable = () ->
                        loadFriends(keyword, version);

                searchHandler.postDelayed(
                        searchRunnable,
                        SEARCH_DELAY_MS
                );
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    // 2. 현재 검색어 기준 목록 새로고침
    private void refreshFriends() {

        cancelFriendSearch();

        String keyword = etSearch.getText()
                .toString()
                .trim();

        friendList.removeAllViews();

        tvCount.setText(
                keyword.isEmpty()
                        ? "내 친구"
                        : "검색 결과"
        );

        loadFriends(keyword, searchVersion);
    }

    private void cancelFriendSearch() {

        searchVersion++;

        if (searchRunnable != null) {
            searchHandler.removeCallbacks(searchRunnable);
            searchRunnable = null;
        }

        if (friendsCall != null) {
            friendsCall.cancel();
            friendsCall = null;
        }
    }

    // 3. 서버 친구 목록 조회
    private void loadFriends(String keyword, int version) {

        showStatus("친구 목록을 불러오는 중...");

        friendsCall = friendRepository.getFriends(
                keyword.isEmpty() ? null : keyword,
                new ApiCallback<FriendListDto>() {

                    @Override
                    public void onSuccess(FriendListDto data) {

                        if (isFinishing()
                                || isDestroyed()
                                || version != searchVersion) {
                            return;
                        }

                        friendList.removeAllViews();

                        if (data == null || data.friends == null) {
                            showStatus("친구 목록을 불러오지 못했어요.");
                            return;
                        }

                        int count = data.friends.size();

                        tvCount.setText(
                                keyword.isEmpty()
                                        ? "내 친구 " + count + "명"
                                        : "검색 결과 " + count + "명"
                        );

                        if (count == 0) {

                            showStatus(
                                    keyword.isEmpty()
                                            ? "등록된 친구가 없어요."
                                            : "검색 결과가 없어요."
                            );

                            return;
                        }

                        tvStatus.setVisibility(View.GONE);

                        for (FriendListDto.FriendItem friend
                                : data.friends) {

                            addFriendCard(friend);
                        }
                    }

                    @Override
                    public void onError(ApiError error) {

                        if (isFinishing()
                                || isDestroyed()
                                || version != searchVersion) {
                            return;
                        }

                        showStatus("친구 목록 조회 실패");
                        showToast(error.userMessage);
                    }
                }
        );
    }

    // 4. 친구 카드 생성
    private void addFriendCard(
            FriendListDto.FriendItem friend) {

        View card = getLayoutInflater().inflate(
                R.layout.item_friend_list,
                friendList,
                false
        );

        ImageView avatar =
                card.findViewById(R.id.iv_friend_list_avatar);

        TextView name =
                card.findViewById(R.id.tv_friend_list_name);

        TextView code =
                card.findViewById(R.id.tv_friend_list_code);

        TextView level =
                card.findViewById(R.id.tv_friend_list_level);

        View btnDelete =
                card.findViewById(R.id.btn_friend_list_delete);

        name.setText(friend.nickname);

        String friendCode = friend.friendCode == null
                ? ""
                : friend.friendCode;

        if (!friendCode.isEmpty()
                && !friendCode.startsWith("#")) {

            friendCode = "#" + friendCode;
        }

        code.setText(friendCode);

        String userTitle = friend.userTitle == null
                ? ""
                : friend.userTitle;

        level.setText(
                "Lv. " + friend.userLevel
                        + (userTitle.isEmpty()
                        ? ""
                        : " · " + userTitle)
        );

        Glide.with(this)
                .load(friend.profileImageUrl)
                .placeholder(R.drawable.profile_sample)
                .fallback(R.drawable.profile_sample)
                .error(R.drawable.profile_sample)
                .circleCrop()
                .into(avatar);

        btnDelete.setEnabled(!deleting);

        btnDelete.setOnClickListener(v ->
                showDeleteDialog(friend));

        friendList.addView(card);
    }

    // 5. 친구 삭제 확인 팝업
    private void showDeleteDialog(
            FriendListDto.FriendItem friend) {

        if (deleting) return;

        new AlertDialog.Builder(this)
                .setTitle("친구 삭제")
                .setMessage(
                        friend.nickname
                                + "님과의 친구 관계를 해제할까요?"
                )
                .setNegativeButton("취소", null)
                .setPositiveButton("삭제", (dialog, which) ->
                        deleteFriend(friend.userId))
                .show();
    }

    // 6. 실제 친구 삭제 API 호출
    private void deleteFriend(int friendId) {

        if (deleting) return;

        cancelFriendSearch();
        setDeleting(true);

        deleteCall = friendRepository.deleteFriend(
                friendId,
                new ApiCallback<FriendDeleteResponse>() {

                    @Override
                    public void onSuccess(
                            FriendDeleteResponse data) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        setDeleting(false);

                        String message =
                                data != null && data.message != null
                                        ? data.message
                                        : "친구 관계가 해제되었습니다.";

                        showToast(message);

                        refreshFriends();
                    }

                    @Override
                    public void onError(ApiError error) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        setDeleting(false);
                        showToast(error.userMessage);

                        refreshFriends();
                    }
                }
        );
    }

    // 삭제 요청 중 중복 조작 방지
    private void setDeleting(boolean value) {

        deleting = value;

        etSearch.setEnabled(!value);
        btnAdd.setEnabled(!value);

        findViewById(R.id.btn_friend_list_back)
                .setEnabled(!value);

        for (int i = 0; i < friendList.getChildCount(); i++) {

            View card = friendList.getChildAt(i);

            card.findViewById(R.id.btn_friend_list_delete)
                    .setEnabled(!value);
        }
    }

    private void showStatus(String message) {

        tvStatus.setText(message);
        tvStatus.setVisibility(View.VISIBLE);
    }

    private void showToast(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {

        cancelFriendSearch();

        searchHandler.removeCallbacksAndMessages(null);

        if (deleteCall != null) {
            deleteCall.cancel();
        }

        super.onDestroy();
    }
}