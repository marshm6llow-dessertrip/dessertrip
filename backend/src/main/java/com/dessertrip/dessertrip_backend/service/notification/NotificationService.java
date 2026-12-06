package com.dessertrip.dessertrip_backend.service.notification;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.dto.notification.NotificationListResponse;
import com.dessertrip.dessertrip_backend.dto.notification.NotificationResponse;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.entity.friend.StickerRequestStatus;
import com.dessertrip.dessertrip_backend.entity.friend.StickerShareStatus;
import com.dessertrip.dessertrip_backend.entity.notification.Notification;
import com.dessertrip.dessertrip_backend.entity.notification.NotificationType;
import com.dessertrip.dessertrip_backend.repository.friend.StickerRequestRepository;
import com.dessertrip.dessertrip_backend.repository.friend.StickerShareRepository;
import com.dessertrip.dessertrip_backend.repository.notification.NotificationRepository;
import com.dessertrip.dessertrip_backend.service.collect.CurrentUserService;
import com.dessertrip.dessertrip_backend.entity.friend.StickerShare;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 알림 조회·읽음 처리·생성 (담당: 배시온)
 * 다른 서비스(친구 요청, 스티커 선물·요청, 좋아요 등)는 notify()만 부르면 된다.
 *
 * 연동 예시 (각 서비스에서 NotificationService 를 생성자로 받아서 사용)
 *   // 친구 요청을 저장한 직후 — target_id 에 방금 저장한 요청 id
 *   notifications.notify(receiver, sender, NotificationType.FRIEND_REQUEST,
 *           sender.getName() + "님이 친구가 되고 싶어 해요.", saved.getId());
 *   // 친구 요청을 수락·거절한 뒤 — 친구 요청 알림은 실제 삭제
 *   notifications.removeFriendRequestNotification(saved.getId());
 *   // 스티커 선물·요청을 수락·거절한 뒤 — 알림은 남기고 읽음 처리 (수락·거절 버튼이 사라짐)
 *   notifications.markHandled(NotificationType.STICKER_SHARE, saved.getId());
 *   // 스티커 요청을 수락·거절한 뒤 — 요청한 사람에게 결과 알림 (target_id 는 sticker_request.id)
 *   notifications.notify(requester, me, accepted ? NotificationType.STICKER_REQUEST_ACCEPT
 *           : NotificationType.STICKER_REQUEST_REJECT, me.getName() + "님이 스티커 요청을 " + (accepted ? "수락" : "거절") + "했어요.",
 *           saved.getId());
 */
@Service
public class NotificationService {

    /** 앱에서 보여 주는 기간 ("최근 30일간의 알림을 확인할 수 있어요") */
    public static final int KEEP_DAYS = 30;

    private final NotificationRepository notificationRepository;
    private final CurrentUserService currentUserService;
    private final StickerShareRepository stickerShareRepository;
    private final StickerRequestRepository stickerRequestRepository;

    public NotificationService(NotificationRepository notificationRepository,
                               CurrentUserService currentUserService,
                               StickerShareRepository stickerShareRepository,
                               StickerRequestRepository stickerRequestRepository) {
        this.notificationRepository = notificationRepository;
        this.currentUserService = currentUserService;
        this.stickerShareRepository = stickerShareRepository;
        this.stickerRequestRepository = stickerRequestRepository;
    }

    // ---------- 조회 / 읽음 ----------

    @Transactional(readOnly = true)
    public NotificationListResponse myNotifications() {
        User me = currentUserService.get();
        LocalDateTime after = LocalDateTime.now().minusDays(KEEP_DAYS);
        List<NotificationResponse> items = notificationRepository
                .findByUser_IdAndCreatedAtAfterOrderByCreatedAtDesc(me.getId(), after)
                .stream().map(this::toResponse).toList();
        long unread = notificationRepository.countByUser_IdAndReadFalseAndCreatedAtAfter(me.getId(), after);
        return new NotificationListResponse(unread, items);
    }

    @Transactional
    public void markRead(Integer notificationId) {
        User me = currentUserService.get();
        Notification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "해당 알림을 찾을 수 없습니다."));
        if (!n.getUser().getId().equals(me.getId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "내 알림만 읽음 처리할 수 있습니다.");
        }
        n.markRead();
    }

    @Transactional
    public int markAllRead() {
        return notificationRepository.markAllRead(currentUserService.get().getId());
    }

    // ---------- 생성 (다른 서비스에서 호출) ----------

    /** 알림 만들기. 자기 자신에게 보내는 알림은 만들지 않는다. */
    @Transactional
    public void notify(User receiver, User sender, String type, String text, Integer targetId) {
        if (sender != null && sender.getId().equals(receiver.getId())) return;
        notificationRepository.save(new Notification(receiver, sender, type, text, targetId));
    }

    /** 친구 요청을 수락·거절·취소하면 그 요청 알림은 실제로 지운다. */
    @Transactional
    public void removeFriendRequestNotification(Integer friendRequestId) {
        notificationRepository.hardDeleteByTypeAndTarget(NotificationType.FRIEND_REQUEST, friendRequestId);
    }

    /** 선물·요청을 처리하면 관련 알림은 읽음으로 바꾼다 (기록은 남김). */
    @Transactional
    public void markHandled(String type, Integer targetId) {
        notificationRepository.findByTypeAndTargetId(type, targetId).forEach(Notification::markRead);
    }

    // ---------- 응답 변환 ----------

    private NotificationResponse toResponse(Notification n) {
        String type = n.getType() == null ? NotificationType.SYSTEM : n.getType();
        String title;
        String body = n.getText();
        switch (type) {
            case NotificationType.FRIEND_REQUEST -> title = "새로운 친구 요청이 도착했어요";
            case NotificationType.FRIEND_ACCEPT -> title = "새 친구가 생겼어요";
            case NotificationType.STICKER_REQUEST -> title = "스티커 요청이 도착했어요";
            case NotificationType.STICKER_REQUEST_ACCEPT -> title = "스티커 요청이 수락됐어요";
            case NotificationType.STICKER_REQUEST_REJECT -> title = "스티커 요청이 거절됐어요";
            case NotificationType.STICKER_SHARE -> title = "새 스티커를 받았어요";
            case NotificationType.LIKE -> title = "내 기록에 공감이 모였어요";
            case NotificationType.COMMENT -> title = "새 댓글이 달렸어요";
            default -> {
                // 소식: 본문 첫 줄 = 제목, 나머지 = 내용
                int newline = body.indexOf('\n');
                title = newline < 0 ? body : body.substring(0, newline);
                body = newline < 0 ? "" : body.substring(newline + 1);
            }
        }
        String category = NotificationType.SYSTEM.equals(type)
                ? "NEWS" : "ACTIVITY";

        User sender = n.getSender();

        String giftMessage = null;
        boolean actionable;

// 스티커 선물 알림인 경우 메시지 및 처리 상태 조회
        if (NotificationType.STICKER_SHARE.equals(type)) {

            StickerShare gift = n.getTargetId() == null
                    ? null
                    : stickerShareRepository.findById(n.getTargetId())
                    .orElse(null);

            // 해당 선물의 실제 수신자인 경우에만 정보 제공
            if (gift != null
                    && gift.getReceiver().getId().equals(n.getUser().getId())) {

                giftMessage = gift.getMessage();

                actionable =
                        gift.getStatus() == StickerShareStatus.PENDING;

            } else {
                actionable = false;
            }

        } else {
            actionable = isActionable(type, n.getTargetId());
        }

        return new NotificationResponse(
                n.getId(),
                type,
                category,
                title,
                body,
                sender == null ? null : sender.getId(),
                sender == null ? null : sender.getName(),
                n.getTargetId(),
                n.isRead(),
                actionable,
                n.getCreatedAt(),
                giftMessage
        );
    }

    /** 알림에서 바로 수락·거절할 수 있는지 (아직 대기 중인 요청인지) */
    private boolean isActionable(String type, Integer targetId) {
        if (targetId == null) return false;
        return switch (type) {
            case NotificationType.FRIEND_REQUEST -> true; // 처리하면 알림이 지워지므로 남아 있으면 대기 중
            case NotificationType.STICKER_REQUEST -> stickerRequestRepository.findById(targetId)
                    .map(r -> r.getStatus() == StickerRequestStatus.PENDING).orElse(false);
            default -> false;
        };
    }
}
