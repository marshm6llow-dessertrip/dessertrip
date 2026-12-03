package com.dessertrip.dessertrip_backend.dto.notification;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

/** 알림 한 개 */
public record NotificationResponse(
        Integer id,
        String type,                                   // NotificationType 값
        String category,                               // ACTIVITY(활동 탭) / NEWS(소식 탭)
        String title,                                  // 굵은 제목 (예: "새로운 친구 요청이 도착했어요")
        String body,                                   // 설명 (예: "소은님이 친구가 되고 싶어 해요.")
        @JsonProperty("sender_id") Integer senderId,
        @JsonProperty("sender_name") String senderName,
        @JsonProperty("target_id") Integer targetId,
        @JsonProperty("is_read") boolean read,
        @JsonProperty("actionable") boolean actionable, // 아직 수락·거절할 수 있는 요청이면 true
        @JsonProperty("created_at") LocalDateTime createdAt) {
}
