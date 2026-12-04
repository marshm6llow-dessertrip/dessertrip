package com.example.dessertrip.ui.my;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dessertrip.BuildConfig;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiErrorParser;
import com.example.dessertrip.ui.collect.core.network.AuthInterceptor;
import com.example.dessertrip.ui.collect.core.network.ImageUploader;
import com.example.dessertrip.ui.collect.core.network.UploadException;
import com.example.dessertrip.ui.collect.data.ProfileDto;
import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.Part;
import retrofit2.http.Query;

/**
 * 프로필 편집 서버 연동. (담당: 배시온)
 * - 닉네임 중복 확인: GET /api/v1/users/check-nickname?user_name= (회원가입과 같은 API)
 * - 저장: PATCH /api/v1/users/me/profile (multipart: request JSON + image 선택)
 */
final class ProfileEditRepository {

    interface Api {
        @GET("api/v1/users/check-nickname")
        Call<Available> checkNickname(@Query("user_name") String userName);

        @Multipart
        @PATCH("api/v1/users/me/profile")
        Call<ProfileDto> update(@Part("request") RequestBody request, @Part MultipartBody.Part image);
    }

    static final class Available {
        @SerializedName("available") boolean available;
    }

    static final class UpdateRequest {
        @SerializedName("user_name") String userName;
        @SerializedName("user_description") String userDescription;
        @SerializedName("remove_image") boolean removeImage;
    }

    private final Api api;
    private final Gson gson = new Gson();
    private final ApiErrorParser parser = new ApiErrorParser(gson);
    private final ImageUploader uploader;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    ProfileEditRepository(@NonNull Context context) {
        Context app = context.getApplicationContext();
        OkHttpClient http = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(DessertApplication.container(app).tokenStore))
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build();
        api = new Retrofit.Builder()
                .baseUrl(BuildConfig.BASE_URL)
                .client(http)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(Api.class);
        uploader = new ImageUploader(app.getContentResolver(), parser);
    }

    void checkNickname(@NonNull String name, @NonNull ApiCallback<Available> cb) {
        parser.enqueue(api.checkNickname(name), cb);
    }

    /** newImage 가 있으면 새 사진으로, removeImage 면 기본 사진으로 */
    void save(@NonNull String name, @NonNull String description, @Nullable Uri newImage, boolean removeImage,
              @NonNull ApiCallback<ProfileDto> cb) {
        UpdateRequest req = new UpdateRequest();
        req.userName = name;
        req.userDescription = description;
        req.removeImage = removeImage && newImage == null;
        final RequestBody body = RequestBody.create(gson.toJson(req), MediaType.parse("application/json"));
        io.execute(() -> {
            try {
                // 사진 읽기·검사(형식, 용량)는 파일 작업이라 백그라운드에서
                final MultipartBody.Part image = newImage == null ? null : uploader.toPart("image", newImage);
                main.post(() -> parser.enqueue(api.update(body, image), cb));
            } catch (final UploadException e) {
                main.post(() -> cb.onError(e.error));
            }
        });
    }

    void shutdown() { io.shutdownNow(); }
}
