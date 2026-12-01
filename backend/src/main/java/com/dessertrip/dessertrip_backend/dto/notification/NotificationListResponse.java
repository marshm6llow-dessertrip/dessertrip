package com.dessertrip.dessertrip_backend.dto.notification;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** GET /api/v1/users/me/notifications 응답 */
public record NotificationListResponse(
        @JsonProperty("unread_count") long unreadCount,
        List<NotificationResponse> notifications) {
}
