package com.example.dessertrip.ui.explore.data;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;
import com.example.dessertrip.ui.collect.data.CollectionDto;

public interface CafeApi {

    @GET("api/v1/cafes")
    Call<CafeDtos.CafeListResponse> getCafes(
            @Query("keyword") String keyword,
            @Query("bounds") String bounds);

    @GET("api/v1/users/me/collection")
    Call<CollectionDto> getMyCollection();
}