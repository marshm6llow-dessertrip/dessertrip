package com.dessertrip.dessertrip_backend.dto.cafe;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 카페 상세 시트의 우리 데이터 (GET /api/v1/cafes/google/{placeId}/desserts). (담당: 배시온)
 * - desserts: 이 카페에서 기록된 디저트를 이름별로 묶은 것 (기록 많은 순) → 메뉴 탭
 * - records : 이 카페로 공유된 커뮤니티 게시글 (최신순, 최대 20개) → 기록 탭
 * 아직 아무도 기록하지 않은 카페면 cafe_id 는 null, 목록은 빈 배열.
 */
public record CafeDetailResponse(
        @JsonProperty("cafe_id") Integer cafeId,
        @JsonProperty("cafe_average_rating") Double cafeAverageRating,
        @JsonProperty("cafe_rating_count") int cafeRatingCount,
        @JsonProperty("record_count") int recordCount,
        /** 내가 저장(북마크)한 카페인지 */
        boolean bookmarked,
        /** 이 카페를 저장한 사람 수 */
        @JsonProperty("save_count") long saveCount,
        List<DessertItem> desserts,
        List<RecordItem> records) {

    public static CafeDetailResponse empty() {
        return new CafeDetailResponse(null, null, 0, 0, false, 0, List.of(), List.of());
    }

    public record DessertItem(
            @JsonProperty("dessert_name") String dessertName,
            String category,
            @JsonProperty("sticker_url") String stickerUrl,
            @JsonProperty("record_count") int recordCount,
            @JsonProperty("average_rating") Double averageRating) { }

    public record RecordItem(
            @JsonProperty("post_id") int postId,
            @JsonProperty("user_name") String userName,
            @JsonProperty("visit_date") String visitDate,
            /** 디저트 이름 (공유 글에 디저트가 없으면 글 제목) */
            String title,
            String text,
            Double rating,
            @JsonProperty("sticker_url") String stickerUrl) { }
}
