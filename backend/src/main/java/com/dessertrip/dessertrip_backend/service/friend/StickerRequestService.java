package com.dessertrip.dessertrip_backend.service.friend;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.dto.friend.*;
import com.dessertrip.dessertrip_backend.entity.collect.Sticker;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.entity.friend.StickerRequest;
import com.dessertrip.dessertrip_backend.entity.friend.StickerRequestStatus;
import com.dessertrip.dessertrip_backend.repository.collect.StickerRepository;
import com.dessertrip.dessertrip_backend.repository.collect.UserRepository;
import com.dessertrip.dessertrip_backend.repository.friend.StickerRequestRepository;
import com.dessertrip.dessertrip_backend.service.collect.CurrentUserService;
import com.dessertrip.dessertrip_backend.entity.notification.NotificationType;
import com.dessertrip.dessertrip_backend.service.notification.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StickerRequestService {

    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final StickerRepository stickerRepository;
    private final StickerRequestRepository stickerRequestRepository;
    private final StickerTransferService stickerTransferService;
    private final NotificationService notificationService;
    public StickerRequestService(
            CurrentUserService currentUserService,
            UserRepository userRepository,
            StickerRepository stickerRepository,
            StickerRequestRepository stickerRequestRepository,
            StickerTransferService stickerTransferService,
            NotificationService notificationService
    ) {
        this.currentUserService = currentUserService;
        this.userRepository = userRepository;
        this.stickerRepository = stickerRepository;
        this.stickerRequestRepository = stickerRequestRepository;
        this.stickerTransferService = stickerTransferService;
        this.notificationService = notificationService;
    }

    /**
     * 스티커 요청 보내기
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StickerRequestCreateResponse sendRequest(
            StickerRequestCreateRequest request
    ) {

        User requester = currentUserService.get();

        // 1. 원본 스티커 조회 및 잠금
        Sticker sticker = stickerRepository
                .findByIdForUpdate(request.stickerId())
                .orElseThrow(() -> new ApiException(
                        ErrorCode.STICKER_NOT_FOUND,
                        "해당 스티커를 찾을 수 없습니다."
                ));

        // 2. 자신의 스티커는 요청할 수 없음
        if (requester.getId().equals(sticker.getUserId())) {
            throw new ApiException(
                    ErrorCode.VALIDATION_FAILED,
                    "자신의 스티커는 요청할 수 없습니다."
            );
        }

        // 3. 선물받은 스티커는 요청할 수 없음
        if (sticker.isPresent()) {
            throw new ApiException(
                    ErrorCode.VALIDATION_FAILED,
                    "선물받은 스티커는 요청할 수 없습니다."
            );
        }

        // 4. 원본 스티커 소유자 조회
        User receiver = userRepository
                .findById(sticker.getUserId())
                .orElseThrow(() -> new ApiException(
                        ErrorCode.NOT_FOUND,
                        "스티커 소유자를 찾을 수 없습니다."
                ));

        // 친구 관계 여부와 관계없이 요청 가능

        // 5. 대기 중이거나 이미 수락된 요청이 있는지 확인
        if (stickerRequestRepository
                .existsByRequester_IdAndSticker_IdAndStatusIn(
                        requester.getId(),
                        sticker.getId(),
                        List.of(
                                StickerRequestStatus.PENDING,
                                StickerRequestStatus.ACCEPTED
                        )
                )) {
            throw new ApiException(
                    ErrorCode.VALIDATION_FAILED,
                    "이미 요청 중이거나 수락된 스티커입니다."
            );
        }

        // 거절된 요청만 존재하는 경우 재요청 가능

        // 6. 새로운 스티커 요청 생성
        StickerRequest stickerRequest = new StickerRequest(
                requester,
                receiver,
                sticker
        );

        StickerRequest saved =
                stickerRequestRepository.saveAndFlush(stickerRequest);

        // 스티커 소유자에게 요청 알림 생성
        notificationService.notify(
                receiver,
                requester,
                NotificationType.STICKER_REQUEST,
                requester.getName() + "님이 스티커를 요청했어요.",
                saved.getId()
        );

        // 7. 응답 반환
        return new StickerRequestCreateResponse(
                saved.getId(),
                sticker.getId(),
                receiver.getId(),
                saved.getStatus(),
                saved.getCreatedAt()
        );
    }

    /**
     * 스티커 요청 수락 또는 거절
     */
    @Transactional
    public StickerRequestUpdateResponse updateRequest(
            Integer requestId,
            StickerRequestUpdateRequest request
    ) {

        User currentUser = currentUserService.get();

        // 1. 허용된 상태인지 확인
        if (request.status() != StickerRequestStatus.ACCEPTED
                && request.status() != StickerRequestStatus.REJECTED) {

            throw new ApiException(
                    ErrorCode.VALIDATION_FAILED,
                    "수락 또는 거절만 가능합니다."
            );
        }

        // 2. 스티커 요청 조회 및 잠금
        StickerRequest stickerRequest = stickerRequestRepository
                .findByIdForUpdate(requestId)
                .orElseThrow(() -> new ApiException(
                        ErrorCode.NOT_FOUND,
                        "해당 스티커 요청을 찾을 수 없습니다."
                ));

        // 3. 요청 수신자 본인인지 확인
        if (!stickerRequest.getRequestReceiver().getId()
                .equals(currentUser.getId())) {

            throw new ApiException(
                    ErrorCode.FORBIDDEN,
                    "해당 스티커 요청을 처리할 권한이 없습니다."
            );
        }

        // 4. 이미 처리된 요청인지 확인
        if (stickerRequest.getStatus()
                != StickerRequestStatus.PENDING) {

            throw new ApiException(
                    ErrorCode.VALIDATION_FAILED,
                    "이미 처리된 스티커 요청입니다."
            );
        }

        Integer receivedStickerId = null;

        // 5. 수락 또는 거절 처리
        if (request.status() == StickerRequestStatus.ACCEPTED) {

            // 원본 스티커 유지, 요청자에게 새 스티커 생성
            receivedStickerId =
                    stickerTransferService.copySticker(
                            stickerRequest.getSticker(),
                            stickerRequest.getRequester()
                    );

            stickerRequest.accept();

        } else {

            // 거절 시 스티커를 생성하지 않음
            stickerRequest.reject();
        }

        // 6. 상태 변경 저장
        StickerRequest saved =
                stickerRequestRepository.saveAndFlush(stickerRequest);

        // 기존 요청 알림은 유지하고 읽음 처리
        notificationService.markHandled(
                NotificationType.STICKER_REQUEST,
                saved.getId()
        );

        // 요청자에게 수락 또는 거절 결과 알림 생성
        boolean accepted =
                saved.getStatus() == StickerRequestStatus.ACCEPTED;

        notificationService.notify(
                saved.getRequester(),
                currentUser,
                accepted
                        ? NotificationType.STICKER_REQUEST_ACCEPT
                        : NotificationType.STICKER_REQUEST_REJECT,
                currentUser.getName() + "님이 스티커 요청을 "
                        + (accepted ? "수락" : "거절") + "했어요.",
                saved.getId()
        );

        // 7. 응답 반환
        return new StickerRequestUpdateResponse(
                saved.getId(),
                saved.getRequester().getId(),
                saved.getSticker().getId(),
                receivedStickerId,
                saved.getStatus(),
                saved.getUpdatedAt()
        );
    }
}