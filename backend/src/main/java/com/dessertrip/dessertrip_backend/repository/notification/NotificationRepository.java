package com.dessertrip.dessertrip_backend.repository.notification;

import com.dessertrip.dessertrip_backend.entity.notification.Notification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {

    /** 최근 알림 (기본 30일), 최신순 */
    @EntityGraph(attributePaths = {"sender"})
    List<Notification> findByUser_IdAndCreatedAtAfterOrderByCreatedAtDesc(Integer userId, LocalDateTime after);

    long countByUser_IdAndReadFalseAndCreatedAtAfter(Integer userId, LocalDateTime after);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Notification n SET n.read = true WHERE n.user.id = :userId AND n.read = false")
    int markAllRead(@Param("userId") Integer userId);

    /** 친구 요청 알림은 실제 삭제 (거절 후 재요청 시 이전 알림이 이어지는 문제 방지) */
    @Modifying(clearAutomatically = true)
    @Query(value = "DELETE FROM notification WHERE notification_type = :type AND target_id = :targetId",
            nativeQuery = true)
    int hardDeleteByTypeAndTarget(@Param("type") String type, @Param("targetId") Integer targetId);

    List<Notification> findByTypeAndTargetId(String type, Integer targetId);
}
