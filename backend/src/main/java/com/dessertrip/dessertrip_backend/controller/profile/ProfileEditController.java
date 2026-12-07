package com.dessertrip.dessertrip_backend.controller.profile;

import com.dessertrip.dessertrip_backend.dto.collect.ProfileResponse;
import com.dessertrip.dessertrip_backend.dto.profile.ProfileUpdateRequest;
import com.dessertrip.dessertrip_backend.service.profile.ProfileEditService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 프로필 편집 — PATCH /api/v1/users/me/profile (담당: 배시온)
 * multipart: request(JSON: user_name, user_description, remove_image) + image(선택, 새 프로필 사진)
 * 응답: 바뀐 내 프로필 (GET /api/v1/users/me/profile 과 같은 모양)
 */
@RestController
@RequestMapping("/api/v1/users/me")
public class ProfileEditController {

    private final ProfileEditService service;

    public ProfileEditController(ProfileEditService service) {
        this.service = service;
    }

    @PatchMapping(value = "/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProfileResponse update(@RequestPart(value = "request", required = false) ProfileUpdateRequest request,
                                  @RequestPart(value = "image", required = false) MultipartFile image) {
        return service.update(request, image);
    }
}
