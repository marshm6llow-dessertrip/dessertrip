package com.example.dessertrip.data;

import com.example.dessertrip.R;
import com.example.dessertrip.data.model.Cafe;
import com.example.dessertrip.data.model.CafeRecord;
import com.example.dessertrip.data.model.MenuItem;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 서버 연동 전까지 쓰는 더미 데이터. 위치·이름은 지도 화면(ExploreFragment)의 샘플 카페 A~H와 같다.
 *
 * 구글 장소 정보(카페 정보 탭)를 테스트하려면:
 *   SAMPLE_CAFE_A 값을 실제 카페의 구글 장소 ID(예: "ChIJ...")로 바꾼다.
 *   장소 ID는 Place ID Finder 페이지에서 카페 이름으로 검색해 복사할 수 있다.
 *   https://developers.google.com/maps/documentation/places/web-service/place-id
 *   "dummy-"로 시작하는 ID는 구글 조회를 하지 않고 아래 더미 값만 보여준다.
 *
 * TODO: 서버(메뉴·사진·기록) 연동 후 삭제
 */
public final class DummyCafeData {

    public static final String SAMPLE_CAFE_A = "dummy-place-a";
    public static final String SAMPLE_CAFE_B = "dummy-place-b";
    public static final String SAMPLE_CAFE_C = "dummy-place-c";
    public static final String SAMPLE_CAFE_D = "dummy-place-d";
    public static final String SAMPLE_CAFE_E = "dummy-place-e";
    public static final String SAMPLE_CAFE_F = "dummy-place-f";
    public static final String SAMPLE_CAFE_G = "dummy-place-g";
    public static final String SAMPLE_CAFE_H = "dummy-place-h";

    private static final List<Cafe> CAFES = Arrays.asList(
            new Cafe(SAMPLE_CAFE_A, "샘플 카페 A",
                    "계절의 과일을 담아, 매일 굽는 작은 케이크집",
                    "서울 마포구 동교로46길 12",
                    "홍대입구역 3번 출구에서 도보 8분",
                    "12:00–20:00 · 매주 화요일 휴무",
                    true, 4.8, 126, 382,
                    37.5642, 126.9232, true,
                    Arrays.asList(R.drawable.sample_yeonnam_cafe_a_dessert, 0, 0),
                    Arrays.asList("케이크", "까눌레"),
                    Arrays.asList(
                            new MenuItem("딸기 구름 케이크", 8500,
                                    R.drawable.sample_yeonnam_cafe_a_dessert, "수집 인기"),
                            new MenuItem("바닐라 까눌레", 3200, 0, "매일 소량 구움"),
                            new MenuItem("얼그레이 쉬폰", 6800, 0, null),
                            new MenuItem("레몬 마들렌", 2800, 0, null),
                            new MenuItem("아메리카노", 4500, 0, null)),
                    null, null,
                    Arrays.asList(
                            new CafeRecord("디저트러버", "딸기 구름 케이크",
                                    "생크림이 가볍고 딸기가 정말 달아요. 창가 자리 추천!", "2026.11.20",
                                    R.drawable.sample_yeonnam_cafe_a_dessert),
                            new CafeRecord("오늘의간식", "바닐라 까눌레",
                                    "겉은 바삭, 속은 쫀득. 오후 3시쯤 가면 갓 구운 걸 먹을 수 있어요.",
                                    "2026.11.18", 0),
                            new CafeRecord("빵순이", "얼그레이 쉬폰",
                                    "향이 진하고 촉촉해요. 포장해서 친구랑 나눠 먹었어요.",
                                    "2026.11.15", 0))),
            new Cafe(SAMPLE_CAFE_B, "샘플 카페 B",
                    "버터 향 가득한 스콘과 구움과자 전문점",
                    "서울 마포구 연남로 00",
                    "홍대입구역 3번 출구에서 도보 10분",
                    "11:00–21:00 · 연중무휴",
                    false, 4.5, 58, 140,
                    37.5627, 126.9250, false,
                    Collections.emptyList(),
                    Arrays.asList("스콘", "구움과자"),
                    Arrays.asList(
                            new MenuItem("버터 스콘", 4500, 0, "수집 인기"),
                            new MenuItem("휘낭시에", 2800, 0, null)),
                    null, null,
                    Collections.emptyList()),
            simpleCafe(SAMPLE_CAFE_C, "샘플 카페 C", 37.5660, 126.9262, "소금빵", "소금빵", 3800),
            simpleCafe(SAMPLE_CAFE_D, "샘플 카페 D", 37.5590, 126.9300, "까눌레", "바닐라 까눌레", 4200),
            simpleCafe(SAMPLE_CAFE_E, "샘플 카페 E", 37.5655, 126.9215, "케이크", "치즈 케이크", 6500),
            simpleCafe(SAMPLE_CAFE_F, "샘플 카페 F", 37.5700, 126.9400, "쿠키", "초코칩 쿠키", 3500),
            simpleCafe(SAMPLE_CAFE_G, "샘플 카페 G", 37.5530, 126.9100, "휘낭시에", "휘낭시에 세트", 9000),
            simpleCafe(SAMPLE_CAFE_H, "샘플 카페 H", 37.5450, 126.9400, "크루아상", "버터 크루아상", 4800)
    );

    /** 지도 샘플 카페용 간단한 더미 (대표 메뉴 1개, 기록 없음) */
    private static Cafe simpleCafe(String id, String name, double lat, double lng,
                                   String category, String menuName, int price) {
        return new Cafe(id, name, category + " 맛집", "주소 정보 준비 중", "교통 정보 준비 중",
                null, true, 4.0, 0, 0, lat, lng, false,
                Collections.emptyList(),
                Collections.singletonList(category),
                Collections.singletonList(new MenuItem(menuName, price, 0, null)),
                null, null, Collections.emptyList());
    }

    private DummyCafeData() { }

    public static List<Cafe> getCafes() {
        return CAFES;
    }

    /** 없는 id면 null */
    public static Cafe findById(String placeId) {
        if (placeId == null) return null;
        for (Cafe cafe : CAFES) {
            if (placeId.equals(cafe.getPlaceId())) return cafe;
        }
        return null;
    }
}
