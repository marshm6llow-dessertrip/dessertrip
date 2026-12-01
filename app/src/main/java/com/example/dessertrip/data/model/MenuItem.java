package com.example.dessertrip.data.model;

import androidx.annotation.Nullable;

/**
 * 카페 상세 "디저트 목록"의 카드 한 개.
 * - 우리 메뉴(더미/추후 cafe_menu): 이름 + 가격 + drawable 이미지
 * - 이 카페에서 기록된 디저트(서버): 이름 + "기록 n개 · ★평점" + 스티커 이미지 주소
 */
public class MenuItem {
    private final String name;
    private final int price;       // 원 단위 (기록된 디저트는 0)
    private final int imageRes;    // 서버 연동 전 더미 이미지(drawable). 0이면 빈 칸 표시
    private final String badge;    // 예: "수집 인기", 카테고리 이름. 없으면 null
    @Nullable private final String imageUrl; // 스티커(누끼) 이미지 주소. 있으면 imageRes 대신 사용
    @Nullable private final String subtitle; // 있으면 가격 대신 표시 (예: "기록 3개 · ★4.5")

    public MenuItem(String name, int price, int imageRes, String badge) {
        this(name, price, imageRes, badge, null, null);
    }

    public MenuItem(String name, int price, int imageRes, String badge,
                    @Nullable String imageUrl, @Nullable String subtitle) {
        this.name = name;
        this.price = price;
        this.imageRes = imageRes;
        this.badge = badge;
        this.imageUrl = imageUrl;
        this.subtitle = subtitle;
    }

    /** 이 카페에서 기록된 디저트 카드 */
    public static MenuItem recorded(String name, @Nullable String category,
                                    @Nullable String stickerUrl, String subtitle) {
        return new MenuItem(name, 0, 0, category, stickerUrl, subtitle);
    }

    public String getName() { return name; }
    public int getPrice() { return price; }
    public int getImageRes() { return imageRes; }
    public String getBadge() { return badge; }
    @Nullable public String getImageUrl() { return imageUrl; }
    @Nullable public String getSubtitle() { return subtitle; }
}
