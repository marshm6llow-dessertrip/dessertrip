package com.example.dessertrip.ui.collect;

import com.example.dessertrip.BuildConfig;
import android.content.Context;

import com.example.dessertrip.ui.auth.data.AuthApi;                 // 추가
import com.example.dessertrip.ui.auth.data.AuthRepository;          // 추가
import com.example.dessertrip.ui.friend.data.FriendApi;
import com.example.dessertrip.ui.friend.data.FriendRepository;

import com.example.dessertrip.ui.archive.sticker.BackgroundRemover;
import com.example.dessertrip.ui.collect.core.network.ApiErrorParser;
import com.example.dessertrip.ui.collect.core.network.AuthInterceptor;
import com.example.dessertrip.ui.collect.core.network.ImageUploader;
import com.example.dessertrip.ui.collect.core.network.SessionEvents;
import com.example.dessertrip.ui.collect.core.network.TokenStore;
import com.example.dessertrip.ui.collect.core.network.UnauthorizedInterceptor;
import com.example.dessertrip.ui.collect.data.DessertApi;
import com.example.dessertrip.ui.collect.data.DessertRepository;

import com.example.dessertrip.ui.trending.data.TrendingDessertApi;
import com.example.dessertrip.ui.trending.data.TrendingDessertRepository;
import com.google.gson.Gson;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import com.example.dessertrip.ui.community.CommunityApi;
import com.example.dessertrip.ui.community.PostRepository;

import com.example.dessertrip.ui.explore.data.CafeApi;
import com.example.dessertrip.ui.explore.data.CafeRepository;

/** 간단한 수동 DI. (Hilt 도입 시 이 클래스를 Module 로 옮기면 된다) */
public class AppContainer {
    public final TokenStore tokenStore;
    public final SessionEvents sessionEvents = new SessionEvents();
    public final DessertRepository repository;
    public final FriendRepository friendRepository;
    public final AuthRepository authRepository;                     // 추가
    public final PostRepository postRepository;
    public final CafeRepository cafeRepository;
    public final TrendingDessertRepository trendingDessertRepository;
    public final BackgroundRemover backgroundRemover;

    public AppContainer(Context context) {
        tokenStore = new TokenStore(context);
        Gson gson = new Gson();
        ApiErrorParser parser = new ApiErrorParser(gson);

        OkHttpClient.Builder http = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(tokenStore))
                .addInterceptor(new UnauthorizedInterceptor(sessionEvents))
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS); // 이미지 업로드
        if (BuildConfig.DEBUG) {
            // BASIC: 본문을 찍지 않고, Authorization 헤더는 가려서 민감 정보 노출 방지
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
            logging.redactHeader("Authorization");
            http.addInterceptor(logging);
        }

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.BASE_URL)
                .client(http.build())
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build();

        DessertApi api = retrofit.create(DessertApi.class);
        FriendApi friendApi = retrofit.create(FriendApi.class);
        AuthApi authApi = retrofit.create(AuthApi.class);

        repository = new DessertRepository(api, parser,
                new ImageUploader(context.getContentResolver(), parser), gson);
        friendRepository = new FriendRepository(friendApi, parser);
        authRepository = new AuthRepository(authApi, parser);
        backgroundRemover = new BackgroundRemover(context);
        CommunityApi communityApi = retrofit.create(CommunityApi.class);
        postRepository = new PostRepository(communityApi, parser, gson);
        CafeApi cafeApi = retrofit.create(CafeApi.class);
        cafeRepository = new CafeRepository(cafeApi, parser);
        TrendingDessertApi trendingApi =
                retrofit.create(TrendingDessertApi.class);

        trendingDessertRepository =
                new TrendingDessertRepository(trendingApi, parser);
    }
}