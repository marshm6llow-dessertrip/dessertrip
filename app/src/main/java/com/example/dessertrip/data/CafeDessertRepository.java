package com.example.dessertrip.data;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.dessertrip.BuildConfig;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.AuthInterceptor;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.GET;
import retrofit2.http.Path;

/**
 * 카페 상세의 "디저트 목록"을 우리 서버에서 가져온다. (담당: 배시온)
 * 구글 API는 메뉴를 주지 않으므로, 사용자들이 이 카페에서 기록한 디저트를 모아 보여준다.
 *
 * 서버 API가 아직 없으면(404 등) 조용히 실패하고, 시트는 디저트 목록을 숨긴다.
 */
public final class CafeDessertRepository {

    interface Api {
        @GET("api/v1/cafes/google/{placeId}/desserts")
        Call<CafeDessertsDto> getDesserts(@Path("placeId") String placeId);

        // 이미 있는 내 도감 통계 API (수집 파트)
        @GET("api/v1/users/me/collection/stats")
        Call<MyStickerStats> getMyStats();
    }

    /** 내 도감 통계 중 카드 멘트에 필요한 값만 */
    public static class MyStickerStats {
        @com.google.gson.annotations.SerializedName("total_sticker_count") public int totalStickerCount;
        @com.google.gson.annotations.SerializedName("remaining_sticker_count") public int remainingStickerCount;
    }

    public interface StatsListener {
        /** 로그인 전이거나 실패하면 null */
        void onStats(@androidx.annotation.Nullable MyStickerStats stats);
    }

    /** 내 도감 스티커 수. 기록하면 바로 바뀌므로 캐시하지 않는다. */
    public static void loadMyStickerStats(@NonNull Context context, @NonNull StatsListener listener) {
        api(context).getMyStats().enqueue(new Callback<MyStickerStats>() {
            @Override
            public void onResponse(@NonNull Call<MyStickerStats> call, @NonNull Response<MyStickerStats> response) {
                listener.onStats(response.isSuccessful() ? response.body() : null);
            }

            @Override
            public void onFailure(@NonNull Call<MyStickerStats> call, @NonNull Throwable t) {
                listener.onStats(null);
            }
        });
    }

    public interface Listener {
        void onLoaded(@NonNull CafeDessertsDto result);
        void onFailed();
    }

    private static Api api;
    // 같은 카페는 앱 실행 중 한 번만 조회 (새 기록 저장 후에는 invalidate 호출)
    private static final Map<String, CafeDessertsDto> CACHE = new HashMap<>();

    private CafeDessertRepository() { }

    public static void load(@NonNull Context context, @NonNull String placeId, @NonNull Listener callback) {
        CafeDessertsDto cached = CACHE.get(placeId);
        if (cached != null) {
            callback.onLoaded(cached);
            return;
        }
        api(context).getDesserts(placeId).enqueue(new Callback<CafeDessertsDto>() {
            @Override
            public void onResponse(@NonNull Call<CafeDessertsDto> call,
                                   @NonNull Response<CafeDessertsDto> response) {
                CafeDessertsDto body = response.body();
                if (!response.isSuccessful() || body == null) {
                    callback.onFailed();
                    return;
                }
                CACHE.put(placeId, body);
                callback.onLoaded(body);
            }

            @Override
            public void onFailure(@NonNull Call<CafeDessertsDto> call, @NonNull Throwable t) {
                callback.onFailed();
            }
        });
    }

    /** 이 카페에 새 기록을 저장했을 때 호출하면 다음에 다시 조회한다. */
    public static void invalidate(@NonNull String placeId) {
        CACHE.remove(placeId);
    }

    private static Api api(Context context) {
        if (api != null) return api;
        // 로그인 토큰은 팀 공용 TokenStore를 그대로 쓴다
        OkHttpClient http = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(
                        DessertApplication.container(context.getApplicationContext()).tokenStore))
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build();
        api = new Retrofit.Builder()
                .baseUrl(BuildConfig.BASE_URL)
                .client(http)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(Api.class);
        return api;
    }
}
