package com.example.dessertrip.ui.notification;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dessertrip.BuildConfig;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.AuthInterceptor;
import com.example.dessertrip.ui.collect.core.network.TokenStore;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.Path;

/**
 * 알림 서버 연동. (담당: 배시온)
 * - 목록: GET /api/v1/users/me/notifications. 불러오기에 실패하면 예시 알림 없이 실패를 알린다.
 * - 수락·거절은 이미 있는 친구 요청 / 스티커 선물 / 스티커 요청 API를 그대로 쓴다.
 * - 마지막 목록을 앱 실행 중에만 기억해 화면을 바로 채운다. 계정(토큰)이 바뀌면 이전 사용자의 목록은 쓰지 않는다.
 */
public final class NotificationRepository {

    interface Api {
        @GET("api/v1/users/me/notifications")
        Call<NotificationItem.ListResponse> list();

        @PATCH("api/v1/users/me/notifications/{id}/read")
        Call<Void> read(@Path("id") int id);

        @PATCH("api/v1/users/me/notifications/read-all")
        Call<Map<String, Integer>> readAll();

        // ---- 이미 있는 요청 처리 API (body: {"status": "ACCEPTED" | "REJECTED"}) ----
        @PATCH("api/v1/users/me/friend-requests/{id}")
        Call<Map<String, Object>> answerFriendRequest(@Path("id") int id, @Body Map<String, String> body);

        @PATCH("api/v1/users/me/sticker-gifts/{id}")
        Call<Map<String, Object>> answerStickerGift(@Path("id") int id, @Body Map<String, String> body);

        @PATCH("api/v1/users/me/sticker-requests/{id}")
        Call<Map<String, Object>> answerStickerRequest(@Path("id") int id, @Body Map<String, String> body);
    }

    public interface ListListener {
        void onLoaded(@NonNull List<NotificationItem> items);

        /** 서버 연결 실패·오류 */
        void onFailed(@NonNull String message);
    }

    public interface ResultListener {
        void onResult(boolean success, @Nullable String message);
    }

    // 서버가 꺼져 있을 때 오래 기다리지 않도록 짧게 (예전 10초 → 3초)
    private static final int CONNECT_TIMEOUT_SEC = 3;
    private static final int READ_TIMEOUT_SEC = 5;

    // 마지막으로 받은 목록 (앱 실행 중에만 유지). 다시 들어오면 이걸 먼저 보여 준다.
    // cachedOwner = 그 목록을 받은 계정의 토큰. 다른 계정으로 바뀌면 캐시를 버린다.
    @Nullable private static List<NotificationItem> cachedItems;
    @Nullable private static String cachedOwner;

    private final Api api;
    private final TokenStore tokenStore;

    public NotificationRepository(@NonNull Context context) {
        tokenStore = DessertApplication.container(context.getApplicationContext()).tokenStore;
        OkHttpClient http = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(tokenStore))
                .connectTimeout(CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
                .readTimeout(READ_TIMEOUT_SEC, TimeUnit.SECONDS)
                .build();
        api = new Retrofit.Builder()
                .baseUrl(BuildConfig.BASE_URL)
                .client(http)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(Api.class);
    }

    /** 지금 계정으로 지난번에 받은 목록 (화면을 바로 채울 때 사용). 없거나 다른 계정 것이면 null */
    @Nullable
    public List<NotificationItem> cached() {
        synchronized (NotificationRepository.class) {
            if (cachedItems == null) return null;
            if (!Objects.equals(cachedOwner, owner())) {   // 계정이 바뀜 → 이전 사용자 알림을 보여 주지 않는다
                clearCache();
                return null;
            }
            return cachedItems;
        }
    }

    /** 로그아웃·계정 전환 때 불러 주면 이전 사용자의 알림 목록을 바로 지운다 */
    public static synchronized void clearCache() {
        cachedItems = null;
        cachedOwner = null;
    }

    public void load(@NonNull ListListener listener) {
        final String requestOwner = owner();
        api.list().enqueue(new Callback<NotificationItem.ListResponse>() {
            @Override
            public void onResponse(@NonNull Call<NotificationItem.ListResponse> call,
                                   @NonNull Response<NotificationItem.ListResponse> response) {
                NotificationItem.ListResponse body = response.body();
                if (response.isSuccessful() && body != null && body.notifications != null) {
                    synchronized (NotificationRepository.class) {
                        // 응답이 오는 사이 계정이 바뀌었으면 저장하지 않는다
                        if (Objects.equals(requestOwner, owner())) {
                            cachedItems = body.notifications;
                            cachedOwner = requestOwner;
                        }
                    }
                    listener.onLoaded(body.notifications);
                } else {
                    listener.onFailed("알림을 불러오지 못했어요. (" + response.code() + ")");
                }
            }

            @Override
            public void onFailure(@NonNull Call<NotificationItem.ListResponse> call, @NonNull Throwable t) {
                listener.onFailed("알림을 불러오지 못했어요. 인터넷 연결을 확인해 주세요.");
            }
        });
    }

    /** 지금 로그인한 계정을 구분하는 값 (토큰). 로그인 전이면 null */
    @Nullable
    private String owner() {
        return tokenStore.getAccessToken();
    }

    /** 읽음 처리는 실패해도 화면에는 읽음으로 보여준다 (다음에 다시 불러오면 서버 값으로 맞춰짐) */
    public void markRead(int id) {
        api.read(id).enqueue(ignore());
    }

    public void markAllRead() {
        api.readAll().enqueue(ignore());
    }

    /** 친구 요청 / 스티커 선물 / 스티커 요청 수락·거절 */
    public void answer(@NonNull NotificationItem item, boolean accept, @NonNull ResultListener listener) {
        if (item.targetId == null) {
            listener.onResult(false, "처리할 요청 정보를 찾을 수 없어요.");
            return;
        }
        Map<String, String> body = Collections.singletonMap("status", accept ? "ACCEPTED" : "REJECTED");
        Call<Map<String, Object>> call;
        switch (item.type) {
            case NotificationItem.FRIEND_REQUEST:
                call = api.answerFriendRequest(item.targetId, body);
                break;
            case NotificationItem.STICKER_SHARE:
                call = api.answerStickerGift(item.targetId, body);
                break;
            case NotificationItem.STICKER_REQUEST:
                call = api.answerStickerRequest(item.targetId, body);
                break;
            default:
                listener.onResult(false, null);
                return;
        }
        call.enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(@NonNull Call<Map<String, Object>> c, @NonNull Response<Map<String, Object>> r) {
                listener.onResult(r.isSuccessful(), r.isSuccessful() ? null : "요청을 처리하지 못했어요. (" + r.code() + ")");
            }

            @Override
            public void onFailure(@NonNull Call<Map<String, Object>> c, @NonNull Throwable t) {
                listener.onResult(false, "네트워크 연결을 확인해 주세요.");
            }
        });
    }

    private static <T> Callback<T> ignore() {
        return new Callback<T>() {
            @Override public void onResponse(@NonNull Call<T> call, @NonNull Response<T> response) { }
            @Override public void onFailure(@NonNull Call<T> call, @NonNull Throwable t) { }
        };
    }
}
