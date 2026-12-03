package com.example.dessertrip.ui.my;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dessertrip.BuildConfig;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.AuthInterceptor;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * 프로필 "내 게시물": 커뮤니티에 내가 쓴 글. (담당: 배시온)
 * 커뮤니티 API GET /api/v1/posts?author={내 user_id} 를 쓴다. (이지우님 feature/post-api)
 */
final class MyPostRepository {

    private static final int PAGE_SIZE = 50;

    interface Api {
        @GET("api/v1/posts")
        Call<PostPage> posts(@Query("author") long authorId, @Query("sort") String sort,
                             @Query("page") int page, @Query("size") int size);

        @DELETE("api/v1/posts/{postId}")
        Call<Void> delete(@Path("postId") int postId);
    }

    /** 목록 응답 (필요한 값만) */
    static final class PostPage {
        List<Post> posts = new ArrayList<>();
        @SerializedName("total_elements") long totalElements;
    }

    static final class Post {
        @SerializedName("post_id") int postId;
        @SerializedName("post_title") String title = "";
        @SerializedName("thumbnail_url") @Nullable String thumbnailUrl;
        @SerializedName("like_count") long likeCount;
        @SerializedName("comment_count") long commentCount;
        @SerializedName("created_at") @Nullable String createdAt;
    }

    interface Listener {
        void onLoaded(@NonNull List<Post> posts, long total);
        void onFailed(@NonNull String message);
    }

    interface DoneListener {
        void onDone(boolean success);
    }

    private final Api api;

    MyPostRepository(@NonNull Context context) {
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

    void load(long myUserId, @NonNull Listener listener) {
        api.posts(myUserId, "latest", 0, PAGE_SIZE).enqueue(new Callback<PostPage>() {
            @Override
            public void onResponse(@NonNull Call<PostPage> call, @NonNull Response<PostPage> response) {
                PostPage body = response.body();
                if (!response.isSuccessful() || body == null) {
                    listener.onFailed("게시물을 불러오지 못했어요. (" + response.code() + ")");
                    return;
                }
                List<Post> posts = body.posts == null ? new ArrayList<>() : body.posts;
                listener.onLoaded(posts, Math.max(body.totalElements, posts.size()));
            }

            @Override
            public void onFailure(@NonNull Call<PostPage> call, @NonNull Throwable t) {
                listener.onFailed("네트워크 연결을 확인해 주세요.");
            }
        });
    }

    void delete(int postId, @NonNull DoneListener listener) {
        api.delete(postId).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(@NonNull Call<Void> call, @NonNull Response<Void> response) {
                listener.onDone(response.isSuccessful());
            }

            @Override
            public void onFailure(@NonNull Call<Void> call, @NonNull Throwable t) {
                listener.onDone(false);
            }
        });
    }
}
