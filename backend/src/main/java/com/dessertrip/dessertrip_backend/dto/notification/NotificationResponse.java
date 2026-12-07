package com.dessertrip.dessertrip_backend.dto.notification;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

/** 알림 한 개 */
public record NotificationResponse(
        Integer id,
        String type,
        String category,
        String title,
        String body,
        @JsonProperty("sender_id") Integer senderId,
        @JsonProperty("sender_name") String senderName,
        @JsonProperty("target_id") Integer targetId,
        @JsonProperty("is_read") boolean read,
        @JsonProperty("actionable") boolean actionable,
        @JsonProperty("created_at") LocalDateTime createdAt,
        @JsonProperty("gift_message") String giftMessage) {
}