package com.example.dessertrip.ui.cafe.register;

import android.net.Uri;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/** 카페 등록 문의 화면에서 입력 중인 값. 화면 3단계가 이 객체 하나를 같이 채우고, 마지막에 메일 내용이 된다. (담당: 배시온) */
final class CafeRegisterDraft {

    static final int MAX_PHOTOS = 5;
    static final int MAX_MENUS = 10;
    /** 서버로 보내는 요일 값 (월~일 순서) */
    static final String[] DAY_CODES = {"MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"};
    static final String[] DAY_NAMES = {"월", "화", "수", "목", "금", "토", "일"};

    // ---- 1. 기본 정보 ----
    /** 첫 장이 대표 사진 */
    final List<Uri> photos = new ArrayList<>();
    String name = "";
    String intro = "";
    String address = "";
    String addressDetail = "";
    /** 주소 검색으로 위치를 정했을 때만 값이 있다 */
    @Nullable Double latitude;
    @Nullable Double longitude;
    String businessNumber = "";

    // ---- 2. 메뉴 ----
    final List<Menu> menus = new ArrayList<>();

    // ---- 3. 운영 정보 ----
    @Nullable String openTime;      // "HH:mm"
    @Nullable String closeTime;
    final boolean[] closedDays = new boolean[7];
    boolean hasBreak;
    @Nullable String breakStart;
    @Nullable String breakEnd;
    String phone = "";
    String website = "";
    boolean takeout;
    boolean dineIn;
    boolean parking;

    // ---- 문의하신 분 ----
    String ownerName = "";
    String ownerPhone = "";
    String memo = "";
    boolean consent;

    boolean hasLocation() { return latitude != null && longitude != null; }

    boolean isEmpty() {
        return photos.isEmpty() && name.isEmpty() && intro.isEmpty() && address.isEmpty()
                && businessNumber.isEmpty() && menus.isEmpty();
    }

    /** 메뉴 하나 */
    static final class Menu {
        Uri photo;
        String name;
        String category;     // 케이크 / 까눌레 / 빵 / 기타
        int price;
        String description;
        boolean signature;

        Menu(Uri photo, String name, String category, int price, String description, boolean signature) {
            this.photo = photo;
            this.name = name;
            this.category = category;
            this.price = price;
            this.description = description;
            this.signature = signature;
        }
    }
}
