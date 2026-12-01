package com.example.dessertrip.ui.notification;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dessertrip.BuildConfig;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.AuthInterceptor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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
 * - 알림 API는 아직 서버에 없어서(제안 코드 전달 상태) 불러오기에 실패하면 예시 알림(Figma 화면)을 보여준다.
 * - 수락·거절은 이미 있는 친구 요청 / 스티커 선물 / 스티커 요청 API를 그대로 쓴다.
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
        /** demo = true 이면 서버 대신 예시 알림 */
        void onLoaded(@NonNull List<NotificationItem> items, boolean demo);
    }

    public interface ResultListener {
        void onResult(boolean success, @Nullable String message);
    }

    // 서버가 꺼져 있을 때 오래 기다리지 않도록 짧게 (예전 10초 → 3초)
    private static final int CONNECT_TIMEOUT_SEC = 3;
    private static final int READ_TIMEOUT_SEC = 5;

    // 마지막으로 받은 목록 (앱 실행 중에만 유지). 다시 들어오면 이걸 먼저 보여 준다.
    @Nullable private static List<NotificationItem> cachedItems;
    private static boolean cachedDemo;

    private final Api api;

    public NotificationRepository(@NonNull Context context) {
        OkHttpClient http = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(
                        DessertApplication.container(context.getApplicationContext()).tokenStore))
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

    /** 지난번에 받은 목록이 있으면 (화면을 바로 채울 때 사용). 없으면 null */
    @Nullable
    public static List<NotificationItem> cached() {
        return cachedItems;
    }

    public static boolean cachedIsDemo() {
        return cachedDemo;
    }

    public void load(@NonNull ListListener listener) {
        api.list().enqueue(new Callback<NotificationItem.ListResponse>() {
            @Override
            public void onResponse(@NonNull Call<NotificationItem.ListResponse> call,
                                   @NonNull Response<NotificationItem.ListResponse> response) {
                NotificationItem.ListResponse body = response.body();
                if (response.isSuccessful() && body != null && body.notifications != null) {
                    deliver(body.notifications, false, listener);
                } else {
                    deliverDemo(listener);
                }
            }

            @Override
            public void onFailure(@NonNull Call<NotificationItem.ListResponse> call, @NonNull Throwable t) {
                deliverDemo(listener);
            }
        });
    }

    private static void deliver(List<NotificationItem> items, boolean demo, ListListener listener) {
        cachedItems = items;
        cachedDemo = demo;
        listener.onLoaded(items, demo);
    }

    /** 예시 알림은 한 번만 만들어서, 읽음·수락 상태가 다시 들어와도 유지되게 한다. */
    private static void deliverDemo(ListListener listener) {
        if (cachedDemo && cachedItems != null) {
            listener.onLoaded(cachedItems, true);
            return;
        }
        deliver(demoItems(), true, listener);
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

    /** 서버 알림 API가 생기기 전 예시 (Figma 알림 화면 내용) */
    static List<NotificationItem> demoItems() {
        LocalDateTime now = LocalDateTime.now();
        List<NotificationItem> items = new ArrayList<>();
        items.add(NotificationItem.of(-1, NotificationItem.FRIEND_REQUEST, NotificationItem.CATEGORY_ACTIVITY,
                "새로운 친구 요청이 도착했어요", "소은님이 친구가 되고 싶어 해요.", null, false, true, now));
        items.add(NotificationItem.of(-2, NotificationItem.LIKE, NotificationItem.CATEGORY_ACTIVITY,
                "내 기록에 공감이 모였어요", "딸기 구름 케이크 기록에 하트 5개가 달렸어요.", null, true, false,
                now.minusMinutes(30)));
        items.add(NotificationItem.of(-3, NotificationItem.STICKER_SHARE, NotificationItem.CATEGORY_ACTIVITY,
                "새 스티커를 받았어요", "까눌레 스티커가 도감에 추가됐어요.", null, true, false,
                now.minusHours(2)));
        items.add(NotificationItem.of(-4, NotificationItem.SYSTEM, NotificationItem.CATEGORY_NEWS,
                "이번 주말, 연남동 디저트 산책 어때요?", "새로 발견한 카페를 만나보세요.", null, true, false,
                now.minusDays(1)));
        items.add(NotificationItem.of(-5, NotificationItem.SYSTEM, NotificationItem.CATEGORY_NEWS,
                "디저트립에 오신 것을 환영해요", "첫 번째 달콤한 기록을 남겨보세요.", null, true, false,
                now.minusDays(3)));
        return items;
    }
}
