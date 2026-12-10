package com.dessertrip.dessertrip_backend.controller.passport;

import com.dessertrip.dessertrip_backend.dto.passport.PassportExportRequest;
import com.dessertrip.dessertrip_backend.service.passport.PassportExportService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 디저트 여권 PNG 내보내기 (프리미엄, AI). (담당: 배시온)
 * - POST /api/v1/passport-export   body {"dessert_ids":[12, 7, 3]} (1~4개, 고른 순서) → image/png
 *   AI 생성이라 수십 초 걸릴 수 있다. 앱은 읽기 타임아웃을 넉넉히(2분 이상) 둔다.
 *   응답 헤더 X-Passport-Demo: true 면 실제 생성이 아닌 예시 이미지 (앱은 "예시 이미지"로 표시)
 * - GET  /api/v1/passport-export/quota → {"remaining_today": 3, "max_items": 4, "demo": false}
 */
@RestController
@RequestMapping("/api/v1/passport-export")
public class PassportExportController {

    private final PassportExportService service;

    public PassportExportController(PassportExportService service) {
        this.service = service;
    }

    @PostMapping(produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> export(@RequestBody PassportExportRequest request) {
        PassportExportService.Result result = service.export(request == null ? null : request.dessertIds());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header("X-Passport-Demo", String.valueOf(result.demo()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"dessert-passport.png\"")
                .body(result.png());
    }

    @GetMapping("/quota")
    public Map<String, Object> quota() {
        return Map.of("remaining_today", service.remainingToday(), "max_items", PassportExportService.MAX_ITEMS,
                "demo", service.demoOnly());
    }
}
