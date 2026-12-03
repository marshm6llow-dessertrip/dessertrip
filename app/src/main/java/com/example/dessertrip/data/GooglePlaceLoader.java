package com.example.dessertrip.data;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.libraries.places.api.Places;
import com.google.android.libraries.places.api.model.AuthorAttribution;
import com.google.android.libraries.places.api.model.AuthorAttributions;
import com.google.android.libraries.places.api.model.OpeningHours;
import com.google.android.libraries.places.api.model.Period;
import com.google.android.libraries.places.api.model.PhotoMetadata;
import com.google.android.libraries.places.api.model.TimeOfWeek;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.api.net.FetchPlaceRequest;
import com.google.android.libraries.places.api.net.FetchResolvedPhotoUriRequest;
import com.google.android.libraries.places.api.net.IsOpenRequest;
import com.google.android.libraries.places.api.net.PlacesClient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 구글 Places API(신규)에서 카페 정보(이름·주소·영업시간·평점·전화·웹사이트)를 가져온다.
 *
 * - API 키는 AndroidManifest의 com.google.android.geo.API_KEY 값(= local.properties의 MAPS_API_KEY)을 같이 쓴다.
 * - 영업시간·전화·평점은 요금이 비싼 항목이라, 같은 카페는 앱 실행 중 한 번만 조회한다(캐시).
 * - "dummy-"로 시작하는 ID는 구글에 없는 더미 카페라 조회하지 않는다.
 * - 사진은 장마다 따로 요청해야 해서(요금 발생) 최대 MAX_PHOTOS장만, 시트를 열 때 가져온다.
 */
public final class GooglePlaceLoader {

    /** 구글에서 받아온 카페 정보 */
    public static final class GooglePlace {
        public final String placeId;
        @Nullable public final String name;
        @Nullable public final String address;
        @NonNull public final List<String> weekdayHours; // "월요일: 오전 10:00~오후 10:00" 형태 7줄
        @Nullable public final Boolean openNow;
        @Nullable public final Double rating;
        @Nullable public final Integer ratingCount;
        @Nullable public final String phone;
        @Nullable public final Uri website;
        /** 사진 정보 (실제 이미지는 loadPhotos로 따로 받는다) */
        @NonNull final List<PhotoMetadata> photos;
        /** 요일별 영업 구간 ("다음에 언제 열고/닫는지" 계산용) */
        @NonNull public final List<OpeningHoursText.Period> periods;
        /** 카페 현지 시간대 (UTC 기준 분). 모르면 null → 기기 시간대 사용 */
        @Nullable public final Integer utcOffsetMinutes;

        GooglePlace(String placeId, @Nullable String name, @Nullable String address,
                    @NonNull List<String> weekdayHours, @Nullable Boolean openNow,
                    @Nullable Double rating, @Nullable Integer ratingCount,
                    @Nullable String phone, @Nullable Uri website,
                    @NonNull List<PhotoMetadata> photos,
                    @NonNull List<OpeningHoursText.Period> periods, @Nullable Integer utcOffsetMinutes) {
            this.placeId = placeId;
            this.name = name;
            this.address = address;
            this.weekdayHours = weekdayHours;
            this.openNow = openNow;
            this.rating = rating;
            this.ratingCount = ratingCount;
            this.phone = phone;
            this.website = website;
            this.photos = photos;
            this.periods = periods;
            this.utcOffsetMinutes = utcOffsetMinutes;
        }

        /** 예) "오전 10:00에 영업 시작" / "오후 10:00에 영업 종료". 정보가 없으면 null */
        @Nullable
        public String nextChangeText() {
            return OpeningHoursText.nextChange(periods, utcOffsetMinutes, openNow, System.currentTimeMillis());
        }

        public boolean hasPhotos() {
            return !photos.isEmpty();
        }

        /** 구글 지도 앱/웹에서 이 장소를 여는 주소 */
        public Uri mapsUri() {
            return Uri.parse("https://www.google.com/maps/search/?api=1&query="
                    + Uri.encode(name == null ? "" : name) + "&query_place_id=" + Uri.encode(placeId));
        }
    }

    public interface Callback {
        void onLoaded(@NonNull GooglePlace place);
        void onFailed(@NonNull String reason);
    }

    /** 구글 사진 한 장: 이미지 주소 + 올린 사람 (출처 표시 필수) */
    public static final class GooglePhoto {
        @NonNull public final Uri uri;
        @Nullable public final String author;

        GooglePhoto(@NonNull Uri uri, @Nullable String author) {
            this.uri = uri;
            this.author = author;
        }
    }

    public interface PhotoCallback {
        /** 받은 사진들 (하나도 못 받으면 빈 목록) */
        void onPhotos(@NonNull List<GooglePhoto> photos);
    }

    public static final int MAX_PHOTOS = 5;
    private static final int PHOTO_MAX_WIDTH = 1200;
    private static final int PHOTO_MAX_HEIGHT = 900;

    private static final String DUMMY_PREFIX = "dummy-";
    private static final String META_API_KEY = "com.google.android.geo.API_KEY";

    // 필요한 항목만 요청한다. (항목이 늘수록 요금 등급이 올라감)
    private static final List<Place.Field> FIELDS = Arrays.asList(
            Place.Field.ID,
            Place.Field.DISPLAY_NAME,
            Place.Field.FORMATTED_ADDRESS,
            Place.Field.OPENING_HOURS,
            Place.Field.CURRENT_OPENING_HOURS,
            Place.Field.UTC_OFFSET,
            Place.Field.BUSINESS_STATUS,
            Place.Field.RATING,
            Place.Field.USER_RATING_COUNT,
            Place.Field.NATIONAL_PHONE_NUMBER,
            Place.Field.WEBSITE_URI,
            Place.Field.PHOTO_METADATAS);

    private static final Map<String, GooglePlace> CACHE = new HashMap<>();
    private static final Map<String, List<GooglePhoto>> PHOTO_CACHE = new HashMap<>();

    @Nullable private static PlacesClient client;

    private GooglePlaceLoader() { }

    /** 구글 조회 대상인 ID인지 (더미 ID면 false) */
    public static boolean isGooglePlaceId(@Nullable String placeId) {
        return placeId != null && !placeId.isEmpty() && !placeId.startsWith(DUMMY_PREFIX);
    }

    public static void load(@NonNull Context context, @NonNull String placeId, @NonNull Callback callback) {
        GooglePlace cached = CACHE.get(placeId);
        if (cached != null) {
            callback.onLoaded(cached);
            return;
        }

        PlacesClient placesClient = getClient(context);
        if (placesClient == null) {
            callback.onFailed("API 키가 없어요. local.properties의 MAPS_API_KEY를 확인해 주세요.");
            return;
        }

        placesClient.fetchPlace(FetchPlaceRequest.newInstance(placeId, FIELDS))
                .addOnSuccessListener(response -> {
                    Place p = response.getPlace();
                    // "지금 영업 중인지"는 따로 물어본다. 실패하면 영업 여부만 비워 둔다.
                    IsOpenRequest openRequest;
                    try {
                        openRequest = IsOpenRequest.newInstance(p, System.currentTimeMillis());
                    } catch (IllegalArgumentException e) {
                        deliver(placeId, p, null, callback);
                        return;
                    }
                    placesClient.isOpen(openRequest)
                            .addOnSuccessListener(r -> deliver(placeId, p, r.isOpen(), callback))
                            .addOnFailureListener(e -> deliver(placeId, p, null, callback));
                })
                .addOnFailureListener(e -> callback.onFailed(
                        "구글 정보를 불러오지 못했어요. (" + e.getMessage() + ")"));
    }

    private static void deliver(String placeId, Place p, @Nullable Boolean openNow, Callback callback) {
        GooglePlace place = toGooglePlace(placeId, p, openNow);
        CACHE.put(placeId, place);
        callback.onLoaded(place);
    }

    private static GooglePlace toGooglePlace(String placeId, Place place, @Nullable Boolean openNow) {
        OpeningHours hours = place.getOpeningHours();
        List<String> weekday = hours != null && hours.getWeekdayText() != null
                ? hours.getWeekdayText() : Collections.emptyList();

        List<PhotoMetadata> photos = new ArrayList<>();
        List<PhotoMetadata> all = place.getPhotoMetadatas();
        if (all != null) {
            for (int i = 0; i < all.size() && i < MAX_PHOTOS; i++) photos.add(all.get(i));
        }

        return new GooglePlace(placeId, place.getDisplayName(), place.getFormattedAddress(),
                weekday, openNow, place.getRating(), place.getUserRatingCount(),
                place.getNationalPhoneNumber(), place.getWebsiteUri(), photos,
                toPeriods(hours), place.getUtcOffsetMinutes());
    }

    /** 구글 영업 구간 → "일요일 0시부터 분" 구간 목록 */
    private static List<OpeningHoursText.Period> toPeriods(@Nullable OpeningHours hours) {
        List<OpeningHoursText.Period> result = new ArrayList<>();
        if (hours == null || hours.getPeriods() == null) return result;
        try {
            for (Period p : hours.getPeriods()) {
                int open = toMinuteOfWeek(p.getOpen());
                if (open < 0) continue;
                int close = p.getClose() == null ? OpeningHoursText.NO_CLOSE : toMinuteOfWeek(p.getClose());
                result.add(new OpeningHoursText.Period(open, close));
            }
        } catch (RuntimeException e) {
            result.clear(); // 형식이 예상과 다르면 "다음 영업" 문구만 생략
        }
        return result;
    }

    private static int toMinuteOfWeek(@Nullable TimeOfWeek time) {
        if (time == null || time.getDay() == null || time.getTime() == null) return -1;
        return OpeningHoursText.dayIndex(time.getDay().name()) * 24 * 60
                + time.getTime().getHours() * 60 + time.getTime().getMinutes();
    }

    /**
     * 카페 사진을 최대 MAX_PHOTOS장 받는다. 순서는 구글이 준 순서를 유지하고,
     * 실패한 사진은 빼고 돌려준다. 같은 카페는 다시 요청하지 않는다(캐시).
     */
    public static void loadPhotos(@NonNull Context context, @NonNull GooglePlace place,
                                  @NonNull PhotoCallback callback) {
        List<GooglePhoto> cached = PHOTO_CACHE.get(place.placeId);
        if (cached != null) {
            callback.onPhotos(cached);
            return;
        }
        PlacesClient placesClient = getClient(context);
        int total = place.photos.size();
        if (placesClient == null || total == 0) {
            callback.onPhotos(Collections.emptyList());
            return;
        }

        GooglePhoto[] slots = new GooglePhoto[total];
        int[] done = {0};
        for (int i = 0; i < total; i++) {
            final int index = i;
            PhotoMetadata meta = place.photos.get(i);
            FetchResolvedPhotoUriRequest request = FetchResolvedPhotoUriRequest.builder(meta)
                    .setMaxWidth(PHOTO_MAX_WIDTH)
                    .setMaxHeight(PHOTO_MAX_HEIGHT)
                    .build();
            placesClient.fetchResolvedPhotoUri(request)
                    .addOnSuccessListener(response -> {
                        Uri uri = response.getUri();
                        if (uri != null) slots[index] = new GooglePhoto(uri, authorOf(meta));
                        finishPhoto(place.placeId, slots, done, callback);
                    })
                    .addOnFailureListener(e -> finishPhoto(place.placeId, slots, done, callback));
        }
    }

    private static void finishPhoto(String placeId, GooglePhoto[] slots, int[] done,
                                    PhotoCallback callback) {
        done[0]++;
        if (done[0] < slots.length) return;
        List<GooglePhoto> result = new ArrayList<>();
        for (GooglePhoto photo : slots) {
            if (photo != null) result.add(photo);
        }
        PHOTO_CACHE.put(placeId, result);
        callback.onPhotos(result);
    }

    /** 사진을 올린 사람 이름 (여러 명이면 쉼표로) */
    @Nullable
    private static String authorOf(PhotoMetadata meta) {
        AuthorAttributions authors = meta.getAuthorAttributions();
        if (authors == null || authors.asList() == null || authors.asList().isEmpty()) return null;
        List<String> names = new ArrayList<>();
        for (AuthorAttribution a : authors.asList()) {
            if (a.getName() != null && !a.getName().isEmpty()) names.add(a.getName());
        }
        return names.isEmpty() ? null : android.text.TextUtils.join(", ", names);
    }

    /** 앱 전체에서 같이 쓰는 PlacesClient (GoogleCafeSearch도 사용). 키가 없으면 null */
    @Nullable
    static PlacesClient sharedClient(Context context) {
        return getClient(context);
    }

    @Nullable
    private static PlacesClient getClient(Context context) {
        if (client != null) return client;
        Context app = context.getApplicationContext();
        if (!Places.isInitialized()) {
            String apiKey = readApiKey(app);
            if (apiKey == null || apiKey.isEmpty()) return null;
            // Locale.KOREAN: 요일·시간을 한국어로 받는다.
            Places.initializeWithNewPlacesApiEnabled(app, apiKey, Locale.KOREAN);
        }
        client = Places.createClient(app);
        return client;
    }

    @Nullable
    private static String readApiKey(Context app) {
        try {
            ApplicationInfo info = app.getPackageManager()
                    .getApplicationInfo(app.getPackageName(), PackageManager.GET_META_DATA);
            Bundle meta = info.metaData;
            return meta == null ? null : meta.getString(META_API_KEY);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }
}
