package com.example.dessertrip.ui.trending.data;

import retrofit2.Call;
import retrofit2.http.GET;

public interface TrendingDessertApi {

    @GET("api/v1/desserts/trending")
    Call<TrendingDessertDto> getTrendingDesserts();
}