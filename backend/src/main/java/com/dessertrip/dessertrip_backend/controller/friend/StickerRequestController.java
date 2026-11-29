package com.dessertrip.dessertrip_backend.controller.friend;

import com.dessertrip.dessertrip_backend.dto.friend.*;
import com.dessertrip.dessertrip_backend.service.friend.StickerRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users/me/sticker-requests")
public class StickerRequestController {

    private final StickerRequestService stickerRequestService;

    public StickerRequestController(
            StickerRequestService stickerRequestService
    ) {
        this.stickerRequestService = stickerRequestService;
    }

    // 스티커 요청 보내기
    @PostMapping
    public ResponseEntity<StickerRequestCreateResponse> sendRequest(
            @Valid @RequestBody StickerRequestCreateRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(stickerRequestService.sendRequest(request));
    }

    // 스티커 요청 수락 또는 거절
    @PatchMapping("/{requestId}")
    public ResponseEntity<StickerRequestUpdateResponse> updateRequest(
            @PathVariable("requestId") Integer requestId,
            @Valid @RequestBody StickerRequestUpdateRequest request
    ) {
        return ResponseEntity.ok(
                stickerRequestService.updateRequest(requestId, request)
        );
    }
}