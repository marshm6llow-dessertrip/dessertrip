package com.dessertrip.dessertrip_backend.service.cafe;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.common.collect.FileUrlResolver;
import com.dessertrip.dessertrip_backend.dto.cafe.GoogleCafeRequest;
import com.dessertrip.dessertrip_backend.dto.cafe.GoogleCafeResponse;
import com.dessertrip.dessertrip_backend.dto.cafe.MapStickersResponse;
import com.dessertrip.dessertrip_backend.entity.collect.Cafe;
import com.dessertrip.dessertrip_backend.entity.collect.Dessert;
import com.dessertrip.dessertrip_backend.repository.cafe.MapStickerRepository;
import com.dessertrip.dessertrip_backend.repository.collect.CafeRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 구글 지도 카페 ↔ 우리 DB 카페 연결. (담당: 배시온)
 * - 지도 핀은 구글 주변 카페. 누군가 그 카페에서 기록하면 장소 ID 로 cafe 행을 만들고(ensure) 그 cafe_id 에 스티커를 붙인다.
 * - 지도는 핀들의 장소 ID 로 스티커를 한 번에 조회한다(stickersFor).
 */
@Service
public class GoogleCafeService {

    public static final int MAX_PLACE_IDS = 40;      // 주변 검색 1~2번 분량
    private static final int STICKERS_PER_CAFE = 5;

    private final CafeRepository cafeRepository;
    private final MapStickerRepository stickerRepository;
    private final FileUrlResolver urls;

    public GoogleCafeService(CafeRepository cafeRepository, MapStickerRepository stickerRepository,
                             FileUrlResolver urls) {
        this.cafeRepository = cafeRepository;
        this.stickerRepository = stickerRepository;
        this.urls = urls;
    }

    /** 장소 ID 로 우리 카페를 찾고, 없으면 만든다. 이미 있으면 그대로 돌려준다. */
    @Transactional
    public GoogleCafeResponse ensure(GoogleCafeRequest req) {
        String placeId = req.googlePlaceId().trim();
        checkLatLng(req.latitude(), req.longitude());
        Optional<Cafe> found = cafeRepository.findByGooglePlaceId(placeId);
        if (found.isPresent()) return toResponse(found.get(), false);
        try {
            Cafe saved = cafeRepository.saveAndFlush(Cafe.fromGoogle(placeId, req.cafeName(),
                    req.address() == null || req.address().isBlank() ? null : req.address().trim(),
                    req.latitude(), req.longitude()));
            return toResponse(saved, true);
        } catch (DataIntegrityViolationException e) {
            // 같은 순간 다른 사용자가 먼저 만들었으면 그걸 쓴다
            return cafeRepository.findByGooglePlaceId(placeId)
                    .map(c -> toResponse(c, false))
                    .orElseThrow(() -> e);
        }
    }

    /** 지도 핀들(구글 장소 ID)에 등록된 스티커. 스티커가 있는 카페만 돌려준다. */
    @Transactional(readOnly = true)
    public MapStickersResponse stickersFor(List<String> rawPlaceIds) {
        Set<String> placeIds = new LinkedHashSet<>();
        if (rawPlaceIds != null) {
            for (String id : rawPlaceIds) {
                if (id == null) continue;
                for (String part : id.split(",")) {          // ?place_ids=a,b 와 ?place_ids=a&place_ids=b 모두 허용
                    if (!part.isBlank()) placeIds.add(part.trim());
                }
            }
        }
        if (placeIds.isEmpty()) return new MapStickersResponse(List.of());
        if (placeIds.size() > MAX_PLACE_IDS) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "place_ids",
                    "장소 ID는 한 번에 " + MAX_PLACE_IDS + "개까지 보낼 수 있어요.");
        }

        Map<Integer, List<Dessert>> byCafe = new LinkedHashMap<>();
        for (Dessert d : stickerRepository.findByCafeGooglePlaceIds(placeIds)) {
            byCafe.computeIfAbsent(d.getCafe().getId(), k -> new ArrayList<>()).add(d);
        }
        List<MapStickersResponse.CafeStickers> cafes = new ArrayList<>();
        for (List<Dessert> list : byCafe.values()) {
            Cafe cafe = list.get(0).getCafe();
            List<MapStickersResponse.StickerItem> stickers = new ArrayList<>();
            for (Dessert d : list) {
                if (stickers.size() >= STICKERS_PER_CAFE) break;
                stickers.add(new MapStickersResponse.StickerItem(d.getId(), d.getName(),
                        d.getCategory() == null ? null : d.getCategory().getName(),
                        urls.toUrl(d.getSticker().getImgUrl())));
            }
            cafes.add(new MapStickersResponse.CafeStickers(cafe.getGooglePlaceId(), cafe.getId(), cafe.getName(),
                    list.size(), stickers));
        }
        return new MapStickersResponse(cafes);
    }

    private static GoogleCafeResponse toResponse(Cafe c, boolean created) {
        return new GoogleCafeResponse(c.getId(), c.getGooglePlaceId(), c.getName(), created);
    }

    private static void checkLatLng(double lat, double lng) {
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "latitude", "위치 값이 올바르지 않아요.");
        }
    }
}
