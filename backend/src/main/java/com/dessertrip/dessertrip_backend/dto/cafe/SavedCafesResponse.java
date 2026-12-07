package com.dessertrip.dessertrip_backend.dto.cafe;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** 내가 저장한 카페 목록 (GET /api/v1/users/me/cafe-bookmarks, 최근 저장 순). (담당: 배시온) */
public record SavedCafesResponse(List<SavedCafe> cafes) {

    public record SavedCafe(
            @JsonProperty("cafe_id") int cafeId,
            @JsonProperty("google_place_id") String googlePlaceId,
            @JsonProperty("cafe_name") String cafeName,
            String address,
            Double latitude,
            Double longitude,
            @JsonProperty("saved_at") String savedAt) { }
}
