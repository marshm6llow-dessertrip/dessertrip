package com.dessertrip.dessertrip_backend.dto.cafe;

import com.fasterxml.jackson.annotation.JsonProperty;

/** 북마크 저장/해제 결과. (담당: 배시온) */
public record CafeBookmarkResponse(
        @JsonProperty("cafe_id") Integer cafeId,
        @JsonProperty("google_place_id") String googlePlaceId,
        boolean bookmarked,
        @JsonProperty("save_count") long saveCount) { }
