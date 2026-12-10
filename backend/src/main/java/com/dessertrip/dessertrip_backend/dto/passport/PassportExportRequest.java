package com.dessertrip.dessertrip_backend.dto.passport;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** 디저트 여권 내보내기 요청: 고른 도감 항목(디저트) id 1~4개, 고른 순서대로. (담당: 배시온) */
public record PassportExportRequest(@JsonProperty("dessert_ids") List<Integer> dessertIds) { }
