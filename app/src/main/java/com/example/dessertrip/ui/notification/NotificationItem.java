package com.example.dessertrip.ui.notification;

import androidx.annotation.Nullable;

import com.google.gson.annotations.SerializedName;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 알림 한 개 (서버 GET /api/v1/users/me/notifications 응답 형식, 서버 제안 코드와 같은 필드). 담당: 배시온
 */
public class NotificationItem {

    // 서버 notification_type 값
    public static final String FRIEND_REQUEST = "FRIEND_REQUEST";
    public static final String FRIEND_ACCEPT = "FRIEND_ACCEPT";
    public static final String STICKER_REQUEST = "STICKER_REQUEST";
    public static final String STICKER_SHARE = "STICKER_SHARE";
    public static final String LIKE = "LIKE";
    public static final String COMMENT = "COMMENT";
    public static final String SYSTEM = "SYSTEM";

    public static final String CATEGORY_ACTIVITY = "ACTIVITY"; // 활동 탭
    public static final String CATEGORY_NEWS = "NEWS";         // 소식 탭

    public int id;
    public String type = SYSTEM;
    public String category = CATEGORY_NEWS;
    public String title = "";
    public String body = "";
    @SerializedName("sender_id") @Nullable public Integer senderId;
    @SerializedName("sender_name") @Nullable public String senderName;
    @SerializedName("target_id") @Nullable public Integer targetId;
    @SerializedName("is_read") public boolean read;
    /** 아직 수락·거절할 수 있는 요청이면 true */
    public boolean actionable;
    /** "2026-11-30T09:41:00" 형식 (서버 시간 = 한국 시간) */
    @SerializedName("created_at") public String createdAt;

    /** 목록 응답 */
    public static class ListResponse {
        @SerializedName("unread_count") public long unreadCount;
        public List<NotificationItem> notifications = new ArrayList<>();
    }

    /** 카드 위쪽 작은 분류 글자 (친구 / 활동 / 스티커 / 소식) */
    public String categoryLabel() {
        switch (type) {
            case FRIEND_REQUEST:
            case FRIEND_ACCEPT:
                return "친구";
            case STICKER_REQUEST:
            case STICKER_SHARE:
                return "스티커";
            case LIKE:
            case COMMENT:
                return "활동";
            default:
                return "소식";
        }
    }

    public boolean isNews() {
        return CATEGORY_NEWS.equals(category) || SYSTEM.equals(type);
    }

    @Nullable
    public LocalDateTime createdTime() {
        if (createdAt == null) return null;
        try {
            String text = createdAt.length() > 19 ? createdAt.substring(0, 19) : createdAt; // 소수점 초 버림
            return LocalDateTime.parse(text);
        } catch (RuntimeException e) {
            return null;
        }
    }

    static NotificationItem of(int id, String type, String category, String title, String body,
                               @Nullable Integer targetId, boolean read, boolean actionable, LocalDateTime time) {
        NotificationItem item = new NotificationItem();
        item.id = id;
        item.type = type;
        item.category = category;
        item.title = title;
        item.body = body;
        item.targetId = targetId;
        item.read = read;
        item.actionable = actionable;
        item.createdAt = time.withNano(0).toString();
        return item;
    }
}
