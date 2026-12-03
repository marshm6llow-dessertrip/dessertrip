package com.example.dessertrip.ui.my;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dessertrip.BuildConfig;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.AuthInterceptor;
import com.example.dessertrip.ui.collect.data.CollectionDto;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.GET;
import retrofit2.http.Query;

/**
 * 프로필 "나의 기록" 목록. (담당: 배시온)
 * 도감 목록 API(GET /api/v1/users/me/collection)를 최신순으로 받아 테이스팅 노트가 있는 것만 쓴다.
 * 날짜(created_at)가 필요해서 도감 파트의 변환 모델(ArchiveItemDto) 대신 원래 응답을 직접 받는다.
 */
final class MyRecordRepository {

    interface Api {
        @GET("api/v1/users/me/collection")
        Call<CollectionDto> collection(@Query("sort") String sort);
    }

    interface Listener {
        void onLoaded(@NonNull List<Record> records);
        void onFailed(@NonNull String message);
    }

    /** 나의 기록 한 줄 */
    static final class Record {
        final long dessertId;
        final String name;
        @Nullable final String cafeName;
        @Nullable final String stickerUrl;
        @Nullable final String createdAt;

        Record(long dessertId, String name, @Nullable String cafeName,
               @Nullable String stickerUrl, @Nullable String createdAt) {
            this.dessertId = dessertId;
            this.name = name;
            this.cafeName = cafeName;
            this.stickerUrl = stickerUrl;
            this.createdAt = createdAt;
        }

        /** "오후의 조각 · 2026. 10. 29" (카페나 날짜가 없으면 있는 것만) */
        String subtitle() {
            String date = dateText(createdAt);
            boolean hasCafe = cafeName != null && !cafeName.isEmpty();
            if (hasCafe && date != null) return cafeName + " · " + date;
            if (hasCafe) return cafeName;
            return date == null ? "카페 정보 없음" : date;
        }

        /** "2026-10-29T14:03:00" → "2026. 10. 29" */
        @Nullable
        static String dateText(@Nullable String iso) {
            if (iso == null || iso.length() < 10) return null;
            try {
                int y = Integer.parseInt(iso.substring(0, 4));
                int m = Integer.parseInt(iso.substring(5, 7));
                int d = Integer.parseInt(iso.substring(8, 10));
                return y + ". " + m + ". " + d;
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    private final Api api;

    MyRecordRepository(@NonNull Context context) {
        OkHttpClient http = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(
                        DessertApplication.container(context.getApplicationContext()).tokenStore))
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build();
        api = new Retrofit.Builder()
                .baseUrl(BuildConfig.BASE_URL)
                .client(http)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(Api.class);
    }

    void load(@NonNull Listener listener) {
        api.collection("recent").enqueue(new Callback<CollectionDto>() {
            @Override
            public void onResponse(@NonNull Call<CollectionDto> call, @NonNull Response<CollectionDto> response) {
                CollectionDto body = response.body();
                if (!response.isSuccessful() || body == null) {
                    listener.onFailed("기록을 불러오지 못했어요. (" + response.code() + ")");
                    return;
                }
                List<Record> out = new ArrayList<>();
                if (body.stickers != null) {
                    for (CollectionDto.Item item : body.stickers) {
                        if (!item.hasTastingNote) continue; // 노트를 쓴 것만 "기록"
                        out.add(new Record(item.dessertId,
                                item.dessertName == null ? "" : item.dessertName,
                                item.cafeName, item.stickerImgUrl, item.createdAt));
                    }
                }
                listener.onLoaded(out);
            }

            @Override
            public void onFailure(@NonNull Call<CollectionDto> call, @NonNull Throwable t) {
                listener.onFailed("네트워크 연결을 확인해 주세요.");
            }
        });
    }
}
