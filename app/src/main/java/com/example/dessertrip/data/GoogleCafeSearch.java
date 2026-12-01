package com.example.dessertrip.data;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.gms.maps.model.LatLng;
import com.google.android.libraries.places.api.model.CircularBounds;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.api.net.PlacesClient;
import com.google.android.libraries.places.api.net.SearchNearbyRequest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 지도 화면에서 "주변 카페·베이커리·디저트 가게"를 구글 Places API(신규) Nearby Search로 찾는다. (담당: 배시온)
 *
 * - 한 번에 최대 20곳까지 받는다. (구글 제한)
 * - 핀에 필요한 값(ID·이름·좌표·종류)만 요청한다. 영업시간·평점 등은 핀을 눌렀을 때
 *   GooglePlaceLoader가 따로 가져온다. (요금 절약)
 * - 지도를 움직일 때마다가 아니라 "이 지역 검색"·내 위치·동네 검색 때만 호출한다.
 */
public final class GoogleCafeSearch {

    /** 핀 하나에 필요한 정보 */
    public static final class NearbyCafe {
        public final String placeId;
        public final String name;
        public final LatLng position;
        /** 화면에 보여줄 종류 이름 (카페 / 베이커리 / 디저트) */
        public final String typeLabel;

        NearbyCafe(String placeId, String name, LatLng position, String typeLabel) {
            this.placeId = placeId;
            this.name = name;
            this.position = position;
            this.typeLabel = typeLabel;
        }
    }

    public interface Callback {
        void onResult(@NonNull List<NearbyCafe> cafes);
        void onFailed(@NonNull String reason);
    }

    /** 가장 가까운 지하철역 */
    public static final class NearestStation {
        public final String name;       // 예: "홍대입구역"
        public final int distanceM;     // 직선거리 (m)
        public final int walkMinutes;   // 추정 도보 시간 (분)

        NearestStation(String name, int distanceM, int walkMinutes) {
            this.name = name;
            this.distanceM = distanceM;
            this.walkMinutes = walkMinutes;
        }

        /** 예: "홍대입구역 약 450m · 도보 7분" */
        public String label() {
            String distance = distanceM >= 1000
                    ? String.format(Locale.KOREA, "%.1fkm", distanceM / 1000f)
                    : String.format(Locale.KOREA, "%dm", Math.round(distanceM / 10f) * 10);
            return name + " 약 " + distance + " · 도보 " + walkMinutes + "분";
        }
    }

    public interface StationCallback {
        /** 반경 안에 역이 없거나 실패하면 null */
        void onStation(@Nullable NearestStation station);
    }

    public static final double STATION_RADIUS_M = 1500; // 이보다 멀면 표시하지 않음
    // 직선거리 → 실제 걷는 거리 보정, 걷는 속도 (분당 70m)
    private static final double WALK_DETOUR = 1.3;
    private static final double WALK_M_PER_MIN = 70;

    private static final List<Place.Field> STATION_FIELDS = Arrays.asList(
            Place.Field.ID, Place.Field.DISPLAY_NAME, Place.Field.LOCATION);
    // 같은 카페는 다시 찾지 않는다 (키: 카페 ID). 역이 없던 곳도 기억한다.
    private static final Map<String, NearestStation> STATION_CACHE = new HashMap<>();

    public static final int MAX_RESULTS = 20;      // 구글 Nearby Search 최대값
    public static final double MIN_RADIUS_M = 300;
    public static final double MAX_RADIUS_M = 5000; // 너무 넓으면 유명한 곳만 나와서 제한

    // 찾을 장소 종류 (구글 Table A)
    private static final List<String> TYPES = Arrays.asList("cafe", "bakery", "dessert_shop");
    // dessert_shop을 지원하지 않는 경우를 대비한 예비 목록
    private static final List<String> FALLBACK_TYPES = Arrays.asList("cafe", "bakery");

    private static final List<Place.Field> FIELDS = Arrays.asList(
            Place.Field.ID,
            Place.Field.DISPLAY_NAME,
            Place.Field.LOCATION,
            Place.Field.PRIMARY_TYPE);

    private GoogleCafeSearch() { }

    /**
     * center를 중심으로 radiusMeters 안의 카페를 찾는다.
     * 결과는 구글 인기순(기본값)으로 온다.
     */
    public static void searchNearby(@NonNull Context context, @NonNull LatLng center,
                                    double radiusMeters, @NonNull Callback callback) {
        PlacesClient client = GooglePlaceLoader.sharedClient(context);
        if (client == null) {
            callback.onFailed("API 키가 없어요. local.properties의 MAPS_API_KEY를 확인해 주세요.");
            return;
        }
        double radius = Math.max(MIN_RADIUS_M, Math.min(MAX_RADIUS_M, radiusMeters));
        request(client, center, radius, TYPES, callback, true);
    }

    private static void request(PlacesClient client, LatLng center, double radius,
                                List<String> types, Callback callback, boolean canRetry) {
        SearchNearbyRequest request = SearchNearbyRequest.builder(
                        CircularBounds.newInstance(center, radius), FIELDS)
                .setIncludedTypes(types)
                .setMaxResultCount(MAX_RESULTS)
                .build();

        client.searchNearby(request)
                .addOnSuccessListener(response -> callback.onResult(toCafes(response.getPlaces())))
                .addOnFailureListener(e -> {
                    if (canRetry) {
                        // 종류 이름 문제일 수 있으니 기본 종류로 한 번만 다시 시도
                        request(client, center, radius, FALLBACK_TYPES, callback, false);
                    } else {
                        callback.onFailed("주변 카페를 불러오지 못했어요. (" + e.getMessage() + ")");
                    }
                });
    }

    /**
     * 카페 좌표에서 가장 가까운 지하철역을 찾는다. (구글 Nearby Search, 거리순 1곳)
     * 도보 시간은 직선거리에 우회분(1.3배)을 더해 분당 70m로 계산한 추정치다.
     */
    public static void findNearestStation(@NonNull Context context, @NonNull String cacheKey,
                                          @NonNull LatLng cafe, @NonNull StationCallback callback) {
        if (STATION_CACHE.containsKey(cacheKey)) {
            callback.onStation(STATION_CACHE.get(cacheKey));
            return;
        }
        PlacesClient client = GooglePlaceLoader.sharedClient(context);
        if (client == null) {
            callback.onStation(null);
            return;
        }
        SearchNearbyRequest request = SearchNearbyRequest.builder(
                        CircularBounds.newInstance(cafe, STATION_RADIUS_M), STATION_FIELDS)
                .setIncludedTypes(Arrays.asList("subway_station"))
                .setRankPreference(SearchNearbyRequest.RankPreference.DISTANCE)
                .setMaxResultCount(1)
                .build();

        client.searchNearby(request)
                .addOnSuccessListener(response -> {
                    NearestStation station = null;
                    List<Place> places = response.getPlaces();
                    if (places != null && !places.isEmpty()
                            && places.get(0).getLocation() != null
                            && places.get(0).getDisplayName() != null) {
                        Place p = places.get(0);
                        float[] d = new float[1];
                        android.location.Location.distanceBetween(cafe.latitude, cafe.longitude,
                                p.getLocation().latitude, p.getLocation().longitude, d);
                        int minutes = (int) Math.max(1, Math.round(d[0] * WALK_DETOUR / WALK_M_PER_MIN));
                        station = new NearestStation(stationName(p.getDisplayName()), Math.round(d[0]), minutes);
                    }
                    STATION_CACHE.put(cacheKey, station);
                    callback.onStation(station);
                })
                // 실패는 캐시하지 않는다 (다음에 다시 시도)
                .addOnFailureListener(e -> callback.onStation(null));
    }

    /** "홍대입구역 2호선" → "홍대입구역", "합정" → "합정역" */
    private static String stationName(String raw) {
        String name = raw.trim();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.+?역)(?=\\s|\\(|$)").matcher(name);
        if (m.find()) return m.group(1);
        int space = name.indexOf(' ');
        return (space > 0 ? name.substring(0, space) : name) + "역";
    }

    private static List<NearbyCafe> toCafes(@Nullable List<Place> places) {
        List<NearbyCafe> result = new ArrayList<>();
        if (places == null) return result;
        for (Place p : places) {
            if (p.getId() == null || p.getLocation() == null) continue;
            String name = p.getDisplayName() != null ? p.getDisplayName() : "이름 없는 카페";
            result.add(new NearbyCafe(p.getId(), name, p.getLocation(), typeLabel(p.getPrimaryType())));
        }
        return result;
    }

    private static String typeLabel(@Nullable String primaryType) {
        if (primaryType == null) return "카페";
        switch (primaryType) {
            case "bakery":
                return "베이커리";
            case "dessert_shop":
            case "dessert_restaurant":
            case "confectionery":
            case "ice_cream_shop":
                return "디저트";
            default:
                return "카페";
        }
    }
}
