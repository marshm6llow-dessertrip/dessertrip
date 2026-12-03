package com.example.dessertrip.data.model;

/**
 * 카페에 남겨진 디저트 기록 한 개 (기록 탭에 표시).
 * TODO: 기록 기능(서버) 연동 후 실제 데이터로 교체
 */
public class CafeRecord {
    private final String nickname;
    private final String dessertName;
    private final String content;
    private final String date;      // 예: "2026.11.20"
    private final int stickerRes;   // 서버 연동 전 더미 이미지(drawable). 0이면 빈 칸 표시

    public CafeRecord(String nickname, String dessertName, String content, String date, int stickerRes) {
        this.nickname = nickname;
        this.dessertName = dessertName;
        this.content = content;
        this.date = date;
        this.stickerRes = stickerRes;
    }

    public String getNickname() { return nickname; }
    public String getDessertName() { return dessertName; }
    public String getContent() { return content; }
    public String getDate() { return date; }
    public int getStickerRes() { return stickerRes; }
}
