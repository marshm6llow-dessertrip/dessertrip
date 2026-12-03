package com.example.dessertrip.data.model;

import java.util.Collections;
import java.util.List;

/**
 * 카페 데이터. 지도 화면(정민님)과 카페 상세 시트(시온)가 같이 사용한다.
 *
 * - placeId: 구글 장소 ID(예: "ChIJ...")를 카페 ID로 사용한다.
 * - 이름·주소·영업시간·평점·전화·웹사이트: placeId가 실제 구글 장소 ID면 Places API 값으로 덮어쓴다.
 * - 설명·메뉴·사진·기록/저장 수: 나중에 우리 서버에서 받아온다. (지금은 더미)
 * 필드를 바꿀 때는 지도 담당과 먼저 공유한다.
 */
public class Cafe {
    private final String placeId;
    private final String name;
    private final String description;
    private final String address;
    private final String transitInfo;    // 예: "홍대입구역 3번 출구에서 도보 8분"
    private final String openingHours;   // 예: "12:00 - 20:00 · 매주 화요일 휴무"
    private final boolean openNow;
    private final double rating;
    private final int recordCount;
    private final int saveCount;
    private final double latitude;
    private final double longitude;
    private final boolean featured;      // "디저트립이 사랑한 공간" 표시 여부
    private final List<Integer> photoResIds; // 서버 연동 전 더미 사진(drawable). 비어 있으면 빈 칸 표시
    private final List<String> categories;
    private final List<MenuItem> menus;
    private final String phone;           // 없으면 null (구글 연동 시 구글 값 사용)
    private final String website;         // 없으면 null
    private final List<CafeRecord> records; // 최근 기록 (기록 탭)

    public Cafe(String placeId, String name, String description, String address,
                String transitInfo, String openingHours, boolean openNow, double rating,
                int recordCount, int saveCount, double latitude, double longitude,
                boolean featured, List<Integer> photoResIds,
                List<String> categories, List<MenuItem> menus,
                String phone, String website, List<CafeRecord> records) {
        this.placeId = placeId;
        this.name = name;
        this.description = description;
        this.address = address;
        this.transitInfo = transitInfo;
        this.openingHours = openingHours;
        this.openNow = openNow;
        this.rating = rating;
        this.recordCount = recordCount;
        this.saveCount = saveCount;
        this.latitude = latitude;
        this.longitude = longitude;
        this.featured = featured;
        this.photoResIds = photoResIds;
        this.categories = categories;
        this.menus = menus;
        this.phone = phone;
        this.website = website;
        this.records = records;
    }

    public String getPlaceId() { return placeId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getAddress() { return address; }
    public String getTransitInfo() { return transitInfo; }
    public String getOpeningHours() { return openingHours; }
    public boolean isOpenNow() { return openNow; }
    public double getRating() { return rating; }
    public int getRecordCount() { return recordCount; }
    public int getSaveCount() { return saveCount; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public boolean isFeatured() { return featured; }
    public List<Integer> getPhotoResIds() { return photoResIds; }
    public List<String> getCategories() { return categories; }
    public List<MenuItem> getMenus() { return menus; }
    public String getPhone() { return phone; }
    public String getWebsite() { return website; }
    public List<CafeRecord> getRecords() { return records; }

    /**
     * 구글 주변 검색으로 찾은 카페처럼 우리 데이터(메뉴·사진·기록)가 아직 없는 카페.
     * 이름·좌표만 채워 두고, 나머지는 시트가 구글 상세 정보로 채운다.
     */
    /**
     * 우리 서버(탐색 지도)의 카페. 구글 장소 ID 가 없어서 "dummy-server-" ID 를 붙인다 (구글 조회 안 함).
     * 구글에서 같은 가게를 찾으면 CafeDetailSheet 가 구글 ID 로 다시 띄운다.
     */
    public static Cafe fromServer(String name, @androidx.annotation.Nullable String address,
                                  double latitude, double longitude) {
        String id = String.format(java.util.Locale.ROOT, "dummy-server-%.6f,%.6f", latitude, longitude);
        return new Cafe(id, name, "", address == null ? "" : address, null, null, false, 0,
                0, 0, latitude, longitude, false,
                Collections.<Integer>emptyList(), Collections.<String>emptyList(),
                Collections.<MenuItem>emptyList(), null, null,
                Collections.<CafeRecord>emptyList());
    }

    public static Cafe fromGoogle(String placeId, String name, double latitude, double longitude,
                                  String category) {
        return new Cafe(placeId, name, "", "", null, null, false, 0,
                0, 0, latitude, longitude, false,
                Collections.<Integer>emptyList(),
                category == null ? Collections.<String>emptyList() : Collections.singletonList(category),
                Collections.<MenuItem>emptyList(), null, null,
                Collections.<CafeRecord>emptyList());
    }
}
