package com.dessertrip.dessertrip_backend.dto.cafe;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 구글 지도 카페를 우리 DB 카페로 찾거나 만들기 (POST /api/v1/cafes/google). (담당: 배시온) */
public record GoogleCafeRequest(
        @JsonProperty("google_place_id")
        @NotBlank(message = "구글 장소 ID가 필요해요.") @Size(max = 255, message = "255자 이하여야 합니다.")
        String googlePlaceId,

        @JsonProperty("cafe_name")
        @NotBlank(message = "카페 이름이 필요해요.")
        String cafeName,

        @Size(max = 255, message = "255자 이하여야 합니다.")
        String address,

        @NotNull(message = "위치가 필요해요.") Double latitude,
        @NotNull(message = "위치가 필요해요.") Double longitude) { }
