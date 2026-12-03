package com.dessertrip.dessertrip_backend.dto.cafe;

import com.fasterxml.jackson.annotation.JsonProperty;

/** 구글 카페 ↔ 우리 카페 연결 결과. created = 이번에 새로 만들었는지 */
public record GoogleCafeResponse(
        @JsonProperty("cafe_id") int cafeId,
        @JsonProperty("google_place_id") String googlePlaceId,
        @JsonProperty("cafe_name") String cafeName,
        boolean created) { }
