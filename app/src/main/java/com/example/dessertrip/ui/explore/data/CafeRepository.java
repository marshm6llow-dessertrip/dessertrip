package com.example.dessertrip.ui.explore.data;

import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiErrorParser;
import com.example.dessertrip.ui.collect.data.CollectionDto;

import retrofit2.Call;

public class CafeRepository {

    private final CafeApi api;
    private final ApiErrorParser parser;

    public CafeRepository(CafeApi api, ApiErrorParser parser) {
        this.api = api;
        this.parser = parser;
    }

    // 카페 목록 조회 (bounds: "남서위도,남서경도,북동위도,북동경도", 둘 다 null이면 전체)
    public Call<CafeDtos.CafeListResponse> getCafes(
            String keyword, String bounds, ApiCallback<CafeDtos.CafeListResponse> callback) {
        return parser.enqueue(api.getCafes(keyword, bounds), callback);
    }

    public Call<CollectionDto> getMyCollection(ApiCallback<CollectionDto> callback) {
        return parser.enqueue(api.getMyCollection(), callback);
    }
}