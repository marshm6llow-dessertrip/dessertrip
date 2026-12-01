package com.example.dessertrip.data;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * GET /api/v1/cafes/google/{placeId}/desserts 응답 (서버 담당과 맞출 제안 형식)
 * 이 카페(구글 장소 ID)에서 사용자들이 기록한 디저트를 이름별로 묶은 목록.
 */
public class CafeDessertsDto {
    /** 우리 DB의 카페 id. 아직 기록이 없어 카페가 등록되지 않았으면 null */
    @SerializedName("cafe_id") public Integer cafeId;
    /** 이 카페 기록 별점 평균. 별점 기록이 없으면 null */
    @SerializedName("cafe_average_rating") public Double cafeAverageRating;
    /** 별점을 남긴 기록 수. 0이면 구글 별점을 대신 보여준다 */
    @SerializedName("cafe_rating_count") public int cafeRatingCount;
    public List<Item> desserts = new ArrayList<>();

    public static class Item {
        @SerializedName("dessert_name") public String dessertName = "";
        public String category;
        /** 가장 최근에 기록된 스티커(누끼) 이미지 주소 */
        @SerializedName("sticker_url") public String stickerUrl;
        @SerializedName("record_count") public int recordCount;
        /** 별점 평균. 별점을 남긴 기록이 없으면 null */
        @SerializedName("average_rating") public Double averageRating;
    }
}
