package com.dessertrip.dessertrip_backend.controller.cafe;

import com.dessertrip.dessertrip_backend.dto.cafe.CafeDetailResponse;
import com.dessertrip.dessertrip_backend.dto.cafe.GoogleCafeRequest;
import com.dessertrip.dessertrip_backend.dto.cafe.GoogleCafeResponse;
import com.dessertrip.dessertrip_backend.dto.cafe.MapStickersResponse;
import com.dessertrip.dessertrip_backend.service.cafe.CafeDetailService;
import com.dessertrip.dessertrip_backend.service.cafe.GoogleCafeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 구글 지도 카페 연결 API. (담당: 배시온)
 * - POST /api/v1/cafes/google            : 장소 ID 로 우리 카페 찾기·만들기 → cafe_id (기록할 때 사용)
 * - GET  /api/v1/cafes/google/stickers   : ?place_ids=a,b,c → 그 카페들에 등록된 스티커 (지도 핀)
 * - GET  /api/v1/cafes/google/{placeId}/desserts : 카페 상세 시트의 메뉴(기록된 디저트)·기록(공유 게시글)
 */
@RestController
@RequestMapping("/api/v1/cafes/google")
public class GoogleCafeController {

    private final GoogleCafeService service;
    private final CafeDetailService detailService;

    public GoogleCafeController(GoogleCafeService service, CafeDetailService detailService) {
        this.service = service;
        this.detailService = detailService;
    }

    @PostMapping
    public ResponseEntity<GoogleCafeResponse> ensure(@Valid @RequestBody GoogleCafeRequest request) {
        GoogleCafeResponse result = service.ensure(request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result);
    }

    @GetMapping("/stickers")
    public MapStickersResponse stickers(@RequestParam(name = "place_ids", required = false) List<String> placeIds) {
        return service.stickersFor(placeIds);
    }

    @GetMapping("/{placeId}/desserts")
    public CafeDetailResponse detail(@PathVariable String placeId) {
        return detailService.detail(placeId);
    }
}
