package com.dessertrip.dessertrip_backend.dto.cafe;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 지도 핀(구글 카페)에 띄울 스티커 (GET /api/v1/cafes/google/stickers?place_ids=...). (담당: 배시온)
 * 스티커가 하나라도 있는 카페만 들어간다. 카페마다 최근 스티커 최대 5개.
 */
public record MapStickersResponse(List<CafeStickers> cafes) {

    public record CafeStickers(
            @JsonProperty("google_place_id") String googlePlaceId,
            @JsonProperty("cafe_id") int cafeId,
            @JsonProperty("cafe_name") String cafeName,
            @JsonProperty("sticker_count") int stickerCount,
            List<StickerItem> stickers) { }

    public record StickerItem(
            @JsonProperty("dessert_id") int dessertId,
            @JsonProperty("dessert_name") String dessertName,
            @JsonProperty("dessert_category_name") String categoryName,
            @JsonProperty("sticker_img_url") String stickerImgUrl) { }
}
