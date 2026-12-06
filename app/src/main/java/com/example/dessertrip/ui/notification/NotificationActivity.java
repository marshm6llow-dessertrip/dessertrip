package com.example.dessertrip.ui.notification;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dessertrip.R;
import com.example.dessertrip.ui.community.PostDetailActivity;
import com.example.dessertrip.ui.friend.FriendPlateActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 알림 화면 (Figma "알림"). 담당: 배시온
 * - 탭: 전체 / 활동(친구·좋아요·스티커) / 소식(공지·추천)
 * - "오늘" 알림은 아이콘 카드, 그 이전은 간단 카드. 안 읽은 알림은 분홍 배경(이전 알림은 빨간 점)
 * - 친구 요청·스티커 선물·스티커 요청은 카드를 누르면 팝업에서 수락/거절 (Figma "친구 수락 확인")
 * - 불러오기에 실패하면 예시 알림 대신 안내 문구와 다시 시도를 보여준다 (NotificationRepository)
 * - 수락·거절에 성공하면 목록을 다시 불러와 서버 상태(친구 요청 알림 삭제 등)를 바로 반영한다
 */
public class NotificationActivity extends AppCompatActivity {

    private static final int TAB_ALL = 0;
    private static final int TAB_ACTIVITY = 1;
    private static final int TAB_NEWS = 2;

    private NotificationRepository repository;
    private NotificationAdapter adapter;
    private final List<NotificationItem> allItems = new ArrayList<>();
    private int selectedTab = TAB_ALL;
    private TextView[] tabs;
    private View loading;
    private TextView message;
    private boolean loadedOnce;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification);

        // 상태바·내비게이션바 영역만큼 여백 (다른 화면과 같은 edge-to-edge 대응)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.notification_root), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        findViewById(R.id.btn_notification_back).setOnClickListener(v -> finish());

        tabs = new TextView[]{findViewById(R.id.tab_noti_all), findViewById(R.id.tab_noti_activity),
                findViewById(R.id.tab_noti_news)};
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            tabs[i].setOnClickListener(v -> selectTab(index));
        }

        adapter = new NotificationAdapter(new NotificationAdapter.Listener() {
            @Override
            public void onClick(NotificationItem item) {
                openNotification(item);
            }

            @Override
            public void onReadAll() {
                readAll();
            }
        });
        loading = findViewById(R.id.notification_loading);
        message = findViewById(R.id.notification_message);
        message.setOnClickListener(v -> { if (!loadedOnce) load(); });
        RecyclerView list = findViewById(R.id.notification_list);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        repository = new NotificationRepository(this);
        selectTab(TAB_ALL);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load(); // 다른 화면에서 요청을 처리하고 돌아와도 최신 상태로
    }

    private void load() {
        // 이 계정으로 받은 지난 목록이 있으면 바로 보여 주고 뒤에서 새로 받는다. 처음이면 로딩 표시.
        List<NotificationItem> cached = repository.cached();
        if (cached != null) {
            loadedOnce = true;
            showItems(cached);
        } else {
            message.setVisibility(View.GONE);
            loading.setVisibility(View.VISIBLE);
        }
        repository.load(new NotificationRepository.ListListener() {
            @Override
            public void onLoaded(@NonNull List<NotificationItem> items) {
                if (isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                loadedOnce = true;
                showItems(items);
            }

            @Override
            public void onFailed(@NonNull String error) {
                if (isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                if (loadedOnce) {
                    // 이미 목록이 보이고 있으면 그대로 두고 알리기만 한다
                    Toast.makeText(NotificationActivity.this, error, Toast.LENGTH_SHORT).show();
                } else {
                    allItems.clear();
                    render();
                    message.setText(error + "\n\n눌러서 다시 시도");
                    message.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void showItems(List<NotificationItem> items) {
        allItems.clear();
        allItems.addAll(items);
        render();
    }

    // ----- 탭 -----

    private void selectTab(int index) {
        selectedTab = index;
        for (int i = 0; i < tabs.length; i++) {
            boolean selected = i == index;
            tabs[i].setBackgroundResource(selected ? R.drawable.bg_noti_tab_selected : 0);
            tabs[i].setTextColor(getColor(selected ? R.color.white : R.color.text_secondary));
            tabs[i].setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
        render();
    }

    private void render() {
        if (adapter == null) return;
        // "전체  5": 전체 알림 개수 (Figma처럼 두 칸 띄움)
        tabs[TAB_ALL].setText(allItems.isEmpty() ? "전체"
                : String.format(Locale.KOREA, "전체  %d", allItems.size()));

        List<NotificationItem> shown = new ArrayList<>();
        boolean hasUnread = false;
        for (NotificationItem item : allItems) {
            boolean match = selectedTab == TAB_ALL
                    || (selectedTab == TAB_NEWS) == item.isNews();
            if (!match) continue;
            shown.add(item);
            if (!item.read) hasUnread = true;
        }
        adapter.submit(shown, hasUnread);
        if (loadedOnce) {
            message.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
            if (shown.isEmpty()) {
                message.setText(selectedTab == TAB_NEWS ? "새로운 소식이 없어요"
                        : "아직 도착한 알림이 없어요\n최근 30일간의 알림을 확인할 수 있어요");
            }
        }
    }

    // ----- 동작 -----

    /** 누르면 읽음 처리 후, 수락·거절할 요청이면 팝업, 대상 화면이 있으면 이동 */
    private void openNotification(NotificationItem item) {
        if (item.actionable) {
            showAnswerDialog(item);
            return;
        }
        markRead(item);
        if (item.targetId == null) return;
        switch (item.type) {
            case NotificationItem.LIKE:
            case NotificationItem.COMMENT: {
                Intent intent = new Intent(this, PostDetailActivity.class);
                intent.putExtra("post_id", item.targetId.intValue());
                startActivity(intent);
                break;
            }
            case NotificationItem.FRIEND_ACCEPT: {
                Intent intent = new Intent(this, FriendPlateActivity.class);
                intent.putExtra(FriendPlateActivity.EXTRA_USER_ID, item.targetId.intValue());
                startActivity(intent);
                break;
            }
            default:
                // 친구 요청·스티커 선물·요청은 팝업으로 처리, 스티커 요청 결과 알림은 읽음 처리만
                break;
        }
    }

    /**
     * 수락·거절 팝업 (Figma "친구 수락 확인")
     * 제목 "친구 수락" / "친구요청을 수락하시겠습니까?" / [수락] [거절]
     * 팝업 바깥을 누르면 아무것도 하지 않고 닫힌다 (나중에 다시 처리 가능).
     */
    private void showAnswerDialog(NotificationItem item) {
        String title;
        String message;
        switch (item.type) {
            case NotificationItem.STICKER_SHARE:
                title = "스티커 선물";

                if (item.senderName != null
                        && !item.senderName.trim().isEmpty()) {
                    message = item.senderName
                            + "님이 보낸 스티커를 도감에 추가하시겠습니까?";
                } else {
                    message = "선물받은 스티커를 도감에 추가하시겠습니까?";
                }

                if (item.giftMessage != null
                        && !item.giftMessage.trim().isEmpty()) {
                    message += "\n\n함께 보낸 메시지\n"
                            + item.giftMessage;
                }

                break;
            case NotificationItem.STICKER_REQUEST:
                title = "스티커 요청";
                message = "스티커 요청을 수락하시겠습니까?";
                break;
            default:
                title = "친구 수락";
                message = "친구요청을 수락하시겠습니까?";
                break;
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("수락", (d, which) -> answer(item, true))
                .setNegativeButton("거절", (d, which) -> answer(item, false))
                .create();
        dialog.show();
        // 버튼 글자는 앱 포인트 색 (Figma: 수락·거절 모두 빨간 글자)
        int point = getColor(R.color.primary);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(point);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(point);
    }

    private void markRead(NotificationItem item) {
        if (item.read) return;
        item.read = true;
        repository.markRead(item.id);
        render();
    }

    private void readAll() {
        for (NotificationItem item : allItems) item.read = true;
        repository.markAllRead();
        render();
    }

    private void answer(NotificationItem item, boolean accept) {
        repository.answer(item, accept, (success, error) -> {
            if (isFinishing() || isDestroyed()) return;
            if (success) {
                // 화면에 먼저 반영하고, 서버 목록을 다시 받아 맞춘다
                // (친구 요청 알림은 서버에서 지워지고, 스티커 알림은 버튼 없는 상태로 바뀐다)
                applyAnswer(item, accept ? "수락했어요." : "거절했어요.");
                load();
            } else if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applyAnswer(NotificationItem item, String done) {
        item.actionable = false;
        item.read = true;
        item.body = (item.body == null || item.body.isEmpty() ? "" : item.body + " ") + done;
        render();
    }
}
