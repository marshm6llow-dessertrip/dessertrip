package com.dessertrip.dessertrip_backend.controller.notification;

import com.dessertrip.dessertrip_backend.dto.notification.NotificationListResponse;
import com.dessertrip.dessertrip_backend.service.notification.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 알림 API (담당: 배시온) */
@RestController
@RequestMapping("/api/v1/users/me/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /** 최근 30일 알림 목록 + 안 읽은 개수 */
    @GetMapping
    public NotificationListResponse list() {
        return notificationService.myNotifications();
    }

    /** 알림 하나 읽음 */
    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<Void> read(@PathVariable("notificationId") Integer notificationId) {
        notificationService.markRead(notificationId);
        return ResponseEntity.noContent().build();
    }

    /** 모두 읽음 */
    @PatchMapping("/read-all")
    public Map<String, Integer> readAll() {
        return Map.of("updated_count", notificationService.markAllRead());
    }
}
