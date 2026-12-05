package com.example.dessertrip.ui.trending.data;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class TrendingDessertDto {

    @SerializedName("updated_at")
    public String updatedAt;

    public List<Item> items;

    public static class Item {

        public int rank;

        @SerializedName("category_id")
        public int categoryId;

        @SerializedName("category_name")
        public String categoryName;

        public long count;
    }
}