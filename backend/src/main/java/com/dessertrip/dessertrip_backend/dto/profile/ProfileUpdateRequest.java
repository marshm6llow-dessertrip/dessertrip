package com.dessertrip.dessertrip_backend.dto.profile;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 프로필 편집 (PATCH /api/v1/users/me/profile, multipart 의 "request" 파트). (담당: 배시온)
 * - user_name / user_description: null 이면 그대로 둔다
 * - remove_image: true 면 프로필 사진을 지운다 (기본 사진). 새 사진은 "image" 파트로 보낸다.
 */
public record ProfileUpdateRequest(
        @JsonProperty("user_name") String userName,
        @JsonProperty("user_description") String userDescription,
        @JsonProperty("remove_image") boolean removeImage) { }
