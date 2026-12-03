package com.example.dessertrip.ui.explore.data;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public final class CafeDtos {
    private CafeDtos() { }

    public static class CafeItem {
        @SerializedName("cafe_id") public int cafeId;
        @SerializedName("cafe_name") public String cafeName;
        public double latitude;
        public double longitude;
        public String address;
        @SerializedName("thumbnail_url") public String thumbnailUrl;
        @SerializedName("is_bookmarked") public boolean isBookmarked;
        @SerializedName("google_place_id") public String googlePlaceId;
    }

    public static class CafeListResponse {
        public List<CafeItem> cafes;
        @SerializedName("total_count") public int totalCount;
    }
}