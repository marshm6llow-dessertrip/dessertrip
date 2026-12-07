package com.dessertrip.dessertrip_backend.controller.cafe;

import com.dessertrip.dessertrip_backend.dto.cafe.CafeBookmarkResponse;
import com.dessertrip.dessertrip_backend.dto.cafe.GoogleCafeRequest;
import com.dessertrip.dessertrip_backend.dto.cafe.SavedCafesResponse;
import com.dessertrip.dessertrip_backend.service.cafe.CafeBookmarkService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 카페 북마크 API. (담당: 배시온)
 * - PUT    /api/v1/cafes/google/bookmarks            : 저장 (body = POST /cafes/google 과 같은 카페 정보)
 * - DELETE /api/v1/cafes/google/{placeId}/bookmark   : 해제
 * - GET    /api/v1/users/me/cafe-bookmarks           : 내가 저장한 카페 목록
 */
@RestController
public class CafeBookmarkController {

    private final CafeBookmarkService service;

    public CafeBookmarkController(CafeBookmarkService service) {
        this.service = service;
    }

    @PutMapping("/api/v1/cafes/google/bookmarks")
    public CafeBookmarkResponse add(@Valid @RequestBody GoogleCafeRequest request) {
        return service.add(request);
    }

    @DeleteMapping("/api/v1/cafes/google/{placeId}/bookmark")
    public CafeBookmarkResponse remove(@PathVariable String placeId) {
        return service.remove(placeId);
    }

    @GetMapping("/api/v1/users/me/cafe-bookmarks")
    public SavedCafesResponse mine() {
        return service.mine();
    }
}
