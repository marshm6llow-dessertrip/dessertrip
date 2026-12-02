package com.dessertrip.dessertrip_backend.entity.notification;

import com.dessertrip.dessertrip_backend.entity.collect.BaseTimeEntity;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

/**
 * 알림 (담당: 배시온)
 * - 일반 알림은 논리 삭제(deleted_at). 친구 요청 알림은 처리 시 실제 삭제한다 (스키마 주석 규칙).
 * - target_id: 알림이 가리키는 대상의 id (친구 요청 id, 스티커 선물 id, 스티커 요청 id, 게시글 id 등).
 *   알림 화면에서 바로 수락·거절하거나 해당 화면으로 이동할 때 쓴다.
 */
@Entity
@Table(name = "notification")
@SQLDelete(sql = "UPDATE notification SET deleted_at = NOW() WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
public class Notification extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** 알림을 받는 유저 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** 알림을 보낸 유저 (시스템 알림이면 null) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id")
    private User sender;

    @Column(name = "notification_type")
    private String type;

    @Column(name = "notification_text", nullable = false, length = 2048)
    private String text;

    @Column(name = "target_id")
    private Integer targetId;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    protected Notification() {
    }

    public Notification(User user, User sender, String type, String text, Integer targetId) {
        this.user = user;
        this.sender = sender;
        this.type = type;
        this.text = text;
        this.targetId = targetId;
        this.read = false;
    }

    public void markRead() { this.read = true; }

    public Integer getId() { return id; }
    public User getUser() { return user; }
    public User getSender() { return sender; }
    public String getType() { return type; }
    public String getText() { return text; }
    public Integer getTargetId() { return targetId; }
    public boolean isRead() { return read; }
}
