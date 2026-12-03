package com.example.dessertrip.ui.collect.data;

public class PlaceDto {
    public String id = "";
    public String name = "";
    public String address = "";
    public Double latitude;
    public Double longitude;
    /** 구글 장소 ID (구글 지도 카페와 연결된 카페만). 장소 선택에서 구글 결과와 겹치지 않게 쓴다 */
    public String googlePlaceId;

    public PlaceDto() { }

    public PlaceDto(String id, String name) { this.id = id; this.name = name; }
}
