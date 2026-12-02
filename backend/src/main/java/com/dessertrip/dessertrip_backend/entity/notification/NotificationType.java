package com.dessertrip.dessertrip_backend.entity.notification;

/**
 * notification_type 값 (DB에는 문자열로 저장). 앱 알림 화면의 탭·아이콘·제목이 이 값으로 정해진다.
 * - 활동 탭: FRIEND_REQUEST, FRIEND_ACCEPT, STICKER_REQUEST, STICKER_REQUEST_ACCEPT, STICKER_REQUEST_REJECT,
 *           STICKER_SHARE, LIKE, COMMENT
 * - 소식 탭: SYSTEM
 */
public final class NotificationType {
    public static final String FRIEND_REQUEST = "FRIEND_REQUEST";   // 친구 요청 받음 (target: friend_request.id) — 처리 시 실제 삭제
    public static final String FRIEND_ACCEPT = "FRIEND_ACCEPT";     // 내 친구 요청이 수락됨 (target: 친구 user.id)
    public static final String STICKER_REQUEST = "STICKER_REQUEST"; // 내 스티커를 요청받음 (target: sticker_request.id)
    public static final String STICKER_REQUEST_ACCEPT = "STICKER_REQUEST_ACCEPT"; // 내 스티커 요청이 수락됨 (target: sticker_request.id)
    public static final String STICKER_REQUEST_REJECT = "STICKER_REQUEST_REJECT"; // 내 스티커 요청이 거절됨 (target: sticker_request.id)
    public static final String STICKER_SHARE = "STICKER_SHARE";     // 스티커 선물 받음 (target: sticker_share.id)
    public static final String LIKE = "LIKE";                       // 내 기록·게시글에 좋아요 (target: post.id)
    public static final String COMMENT = "COMMENT";                 // 내 게시글에 댓글 (target: post.id)
    public static final String SYSTEM = "SYSTEM";                   // 공지·추천 소식. 본문 첫 줄 = 제목, 나머지 = 내용

    private NotificationType() { }
}
