package com.dessertrip.dessertrip_backend.repository.friend;

import com.dessertrip.dessertrip_backend.entity.friend.StickerRequest;
import com.dessertrip.dessertrip_backend.entity.friend.StickerRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface StickerRequestRepository
        extends JpaRepository<StickerRequest, Integer> {

    // 동일 사용자의 동일 스티커 요청 상태 확인
    boolean existsByRequester_IdAndSticker_IdAndStatusIn(
            Integer requesterId,
            Integer stickerId,
            Collection<StickerRequestStatus> statuses
    );

    // 요청 수락 및 거절 처리 시 동시 접근 방지
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM StickerRequest r
            WHERE r.id = :requestId
            """)
    Optional<StickerRequest> findByIdForUpdate(
            @Param("requestId") Integer requestId
    );
}