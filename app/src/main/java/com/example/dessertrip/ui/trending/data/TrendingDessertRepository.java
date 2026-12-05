package com.example.dessertrip.ui.trending.data;

import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiErrorParser;

import retrofit2.Call;

public class TrendingDessertRepository {

    private final TrendingDessertApi api;
    private final ApiErrorParser parser;

    public TrendingDessertRepository(
            TrendingDessertApi api,
            ApiErrorParser parser
    ) {
        this.api = api;
        this.parser = parser;
    }

    public Call<TrendingDessertDto> getTrendingDesserts(
            ApiCallback<TrendingDessertDto> callback
    ) {
        return parser.enqueue(
                api.getTrendingDesserts(),
                callback
        );
    }
}