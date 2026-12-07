package com.example.dessertrip.data;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dessertrip.BuildConfig;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.AuthInterceptor;
import com.google.gson.annotations.SerializedName;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * 구글 지도 카페 ↔ 우리 DB 카페 연결 서버 API. (담당: 배시온)
 * - ensure: 구글 카페를 우리 카페로 찾거나 만들어 cafe_id 를 받는다 (그 카페에서 기록할 때)
 * - stickers: 지도 핀(구글 장소 ID)들에 등록된 스티커를 한 번에 받는다
 * - addBookmark / removeBookmark / savedCafes: 카페 북마크 (cafe_mark)
 */
public final class GoogleCafeLinkRepository {

    interface Api {
        @POST("api/v1/cafes/google")
        Call<LinkedCafe> ensure(@Body LinkRequest request);

        @GET("api/v1/cafes/google/stickers")
        Call<StickersResponse> stickers(@Query("place_ids") String placeIds);

        @PUT("api/v1/cafes/google/bookmarks")
        Call<BookmarkResult> addBookmark(@Body LinkRequest request);

        @DELETE("api/v1/cafes/google/{placeId}/bookmark")
        Call<BookmarkResult> removeBookmark(@Path("placeId") String placeId);

        @GET("api/v1/users/me/cafe-bookmarks")
        Call<SavedCafesResponse> savedCafes();
    }

    public static final class BookmarkResult {
        @SerializedName("cafe_id") public Integer cafeId;
        @SerializedName("google_place_id") public String googlePlaceId;
        @SerializedName("bookmarked") public boolean bookmarked;
        @SerializedName("save_count") public long saveCount;
    }

    static final class SavedCafesResponse {
        @SerializedName("cafes") List<SavedCafe> cafes;
    }

    public static final class SavedCafe {
        @SerializedName("cafe_id") public int cafeId;
        @SerializedName("google_place_id") public String googlePlaceId;
        @SerializedName("cafe_name") public String cafeName;
        @SerializedName("address") public String address;
        @SerializedName("latitude") public Double latitude;
        @SerializedName("longitude") public Double longitude;
        /** yyyy-MM-dd */
        @SerializedName("saved_at") public String savedAt;
    }

    static final class LinkRequest {
        @SerializedName("google_place_id") String googlePlaceId;
        @SerializedName("cafe_name") String cafeName;
        @SerializedName("address") String address;
        @SerializedName("latitude") double latitude;
        @SerializedName("longitude") double longitude;
    }

    public static final class LinkedCafe {
        @SerializedName("cafe_id") public int cafeId;
        @SerializedName("google_place_id") public String googlePlaceId;
        @SerializedName("cafe_name") public String cafeName;
        @SerializedName("created") public boolean created;
    }

    public static final class StickersResponse {
        @SerializedName("cafes") public List<CafeStickers> cafes;
    }

    public static final class CafeStickers {
        @SerializedName("google_place_id") public String googlePlaceId;
        @SerializedName("cafe_id") public int cafeId;
        @SerializedName("cafe_name") public String cafeName;
        @SerializedName("sticker_count") public int stickerCount;
        @SerializedName("stickers") public List<StickerItem> stickers;
    }

    public static final class StickerItem {
        @SerializedName("dessert_id") public int dessertId;
        @SerializedName("dessert_name") public String dessertName;
        @SerializedName("dessert_category_name") public String categoryName;
        @SerializedName("sticker_img_url") public String stickerImgUrl;
    }

    public interface Result<T> {
        void onSuccess(@NonNull T data);

        void onFailed(@NonNull String message);
    }

    /** 서버 제한과 같게 (GoogleCafeService.MAX_PLACE_IDS) */
    public static final int MAX_PLACE_IDS = 40;

    private final Api api;

    public GoogleCafeLinkRepository(@NonNull Context context) {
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

    public void ensure(@NonNull String googlePlaceId, @NonNull String name, @Nullable String address,
                       double latitude, double longitude, @NonNull Result<LinkedCafe> result) {
        LinkRequest req = new LinkRequest();
        req.googlePlaceId = googlePlaceId;
        req.cafeName = name;
        req.address = address;
        req.latitude = latitude;
        req.longitude = longitude;
        api.ensure(req).enqueue(callback(result, "카페 정보를 저장하지 못했어요."));
    }


    public void stickers(@NonNull Collection<String> placeIds, @NonNull Result<List<CafeStickers>> result) {
        java.util.List<String> validIds =
                new java.util.ArrayList<>();

        for (String id : placeIds) {
            if (id != null && !id.isEmpty()
                    && !validIds.contains(id)) {
                validIds.add(id);
            }
        }

        placeIds = validIds;

        if (validIds.size() > MAX_PLACE_IDS) {

            java.util.List<CafeStickers> combined =
                    new java.util.ArrayList<>();

            stickersInBatches(validIds, 0, combined, result);
            return;
        }

        if (placeIds.isEmpty()) {
            result.onSuccess(Collections.<CafeStickers>emptyList());
            return;
        }
        StringBuilder joined = new StringBuilder();
        int n = 0;
        for (String id : placeIds) {
            if (id == null || id.isEmpty()) continue;
            if (n++ >= MAX_PLACE_IDS) break;
            if (joined.length() > 0) joined.append(',');
            joined.append(id);
        }
        api.stickers(joined.toString()).enqueue(new Callback<StickersResponse>() {
            @Override
            public void onResponse(@NonNull Call<StickersResponse> call, @NonNull Response<StickersResponse> response) {
                StickersResponse body = response.body();
                if (response.isSuccessful() && body != null) {
                    result.onSuccess(body.cafes == null ? Collections.<CafeStickers>emptyList() : body.cafes);
                } else {
                    result.onFailed("스티커를 불러오지 못했어요. (" + response.code() + ")");
                }
            }

            @Override
            public void onFailure(@NonNull Call<StickersResponse> call, @NonNull Throwable t) {
                result.onFailed("스티커를 불러오지 못했어요.");
            }
        });
    }

    private void stickersInBatches(
            List<String> ids,
            int start,
            List<CafeStickers> combined,
            Result<List<CafeStickers>> result) {

        if (start >= ids.size()) {
            result.onSuccess(combined);
            return;
        }

        int end = Math.min(start + MAX_PLACE_IDS, ids.size());

        stickers(ids.subList(start, end),
                new Result<List<CafeStickers>>() {

                    @Override
                    public void onSuccess(
                            @NonNull List<CafeStickers> data) {

                        combined.addAll(data);
                        stickersInBatches(ids, end, combined, result);
                    }

                    @Override
                    public void onFailed(@NonNull String message) {
                        result.onFailed(message);
                    }
                });
    }

    /** 카페 저장 (우리 카페가 없으면 서버가 먼저 만든다) */
    public void addBookmark(@NonNull String googlePlaceId, @NonNull String name, @Nullable String address,
                            double latitude, double longitude, @NonNull Result<BookmarkResult> result) {
        LinkRequest req = new LinkRequest();
        req.googlePlaceId = googlePlaceId;
        req.cafeName = name;
        req.address = address;
        req.latitude = latitude;
        req.longitude = longitude;
        api.addBookmark(req).enqueue(callback(result, "카페를 저장하지 못했어요."));
    }

    public void removeBookmark(@NonNull String googlePlaceId, @NonNull Result<BookmarkResult> result) {
        api.removeBookmark(googlePlaceId).enqueue(callback(result, "저장을 해제하지 못했어요."));
    }

    /** 내가 저장한 카페 (최근 저장 순) */
    public void savedCafes(@NonNull Result<List<SavedCafe>> result) {
        api.savedCafes().enqueue(new Callback<SavedCafesResponse>() {
            @Override
            public void onResponse(@NonNull Call<SavedCafesResponse> call, @NonNull Response<SavedCafesResponse> response) {
                SavedCafesResponse body = response.body();
                if (response.isSuccessful() && body != null) {
                    result.onSuccess(body.cafes == null ? Collections.<SavedCafe>emptyList() : body.cafes);
                } else {
                    result.onFailed("저장한 카페를 불러오지 못했어요. (" + response.code() + ")");
                }
            }

            @Override
            public void onFailure(@NonNull Call<SavedCafesResponse> call, @NonNull Throwable t) {
                result.onFailed("저장한 카페를 불러오지 못했어요.");
            }
        });
    }

    private static <T> Callback<T> callback(Result<T> result, String failMessage) {
        return new Callback<T>() {
            @Override
            public void onResponse(@NonNull Call<T> call, @NonNull Response<T> response) {
                T body = response.body();
                if (response.isSuccessful() && body != null) result.onSuccess(body);
                else result.onFailed(failMessage + " (" + response.code() + ")");
            }

            @Override
            public void onFailure(@NonNull Call<T> call, @NonNull Throwable t) {
                result.onFailed(failMessage);
            }
        };
    }
}
