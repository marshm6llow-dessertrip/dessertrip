package com.dessertrip.dessertrip_backend.service.cafe;

import com.dessertrip.dessertrip_backend.dto.cafe.CafeBookmarkResponse;
import com.dessertrip.dessertrip_backend.dto.cafe.GoogleCafeRequest;
import com.dessertrip.dessertrip_backend.dto.cafe.GoogleCafeResponse;
import com.dessertrip.dessertrip_backend.dto.cafe.SavedCafesResponse;
import com.dessertrip.dessertrip_backend.entity.cafe.CafeMark;
import com.dessertrip.dessertrip_backend.entity.collect.Cafe;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.repository.cafe.CafeMarkRepository;
import com.dessertrip.dessertrip_backend.repository.collect.CafeRepository;
import com.dessertrip.dessertrip_backend.service.collect.CurrentUserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 카페 북마크. (담당: 배시온)
 * 지도 카페는 구글 장소 ID 로 다루므로, 저장할 때 우리 카페 행이 없으면 먼저 만든다(GoogleCafeService.ensure).
 */
@Service
public class CafeBookmarkService {

    private final CurrentUserService currentUser;
    private final GoogleCafeService googleCafes;
    private final CafeRepository cafeRepository;
    private final CafeMarkRepository marks;

    public CafeBookmarkService(CurrentUserService currentUser, GoogleCafeService googleCafes,
                               CafeRepository cafeRepository, CafeMarkRepository marks) {
        this.currentUser = currentUser;
        this.googleCafes = googleCafes;
        this.cafeRepository = cafeRepository;
        this.marks = marks;
    }

    /** 저장 (이미 저장돼 있으면 그대로) */
    @Transactional
    public CafeBookmarkResponse add(GoogleCafeRequest req) {
        User me = currentUser.get();
        GoogleCafeResponse cafe = googleCafes.ensure(req);
        if (!marks.existsByUserIdAndCafeId(me.getId(), cafe.cafeId())) {
            try {
                marks.saveAndFlush(new CafeMark(me.getId(), cafe.cafeId()));
            } catch (DataIntegrityViolationException ignored) {
                // 같은 순간 두 번 눌러 이미 저장됨
            }
        }
        return new CafeBookmarkResponse(cafe.cafeId(), cafe.googlePlaceId(), true, marks.countByCafeId(cafe.cafeId()));
    }

    /** 해제 (저장돼 있지 않으면 그대로) */
    @Transactional
    public CafeBookmarkResponse remove(String rawPlaceId) {
        User me = currentUser.get();
        String placeId = rawPlaceId == null ? "" : rawPlaceId.trim();
        Optional<Cafe> cafe = cafeRepository.findByGooglePlaceId(placeId);
        if (cafe.isEmpty()) return new CafeBookmarkResponse(null, placeId, false, 0);
        Integer cafeId = cafe.get().getId();
        marks.findByUserIdAndCafeId(me.getId(), cafeId).ifPresent(marks::delete);
        marks.flush();
        return new CafeBookmarkResponse(cafeId, placeId, false, marks.countByCafeId(cafeId));
    }

    /** 내가 저장한 카페 (최근 저장 순) */
    @Transactional(readOnly = true)
    public SavedCafesResponse mine() {
        User me = currentUser.get();
        List<CafeMark> list = marks.findByUserIdOrderByIdDesc(me.getId());
        List<Integer> ids = new ArrayList<>();
        for (CafeMark m : list) ids.add(m.getCafeId());
        Map<Integer, Cafe> cafes = new HashMap<>();
        for (Cafe c : cafeRepository.findAllById(ids)) cafes.put(c.getId(), c);

        List<SavedCafesResponse.SavedCafe> result = new ArrayList<>();
        for (CafeMark m : list) {
            Cafe c = cafes.get(m.getCafeId());
            if (c == null) continue;
            result.add(new SavedCafesResponse.SavedCafe(c.getId(), c.getGooglePlaceId(), c.getName(), c.getAddress(),
                    c.getLatitude(), c.getLongitude(),
                    m.getCreatedAt() == null ? null : m.getCreatedAt().toLocalDate().toString()));
        }
        return new SavedCafesResponse(result);
    }

    /**
     * 카페 상세용: 내가 저장했는지. 토큰의 사용자 번호만 본다 (없으면 false).
     * CurrentUserService.get() 은 실패 시 예외를 던져 상세 조회 트랜잭션까지 실패시킬 수 있어 여기서는 쓰지 않는다.
     */
    public boolean isMine(Integer cafeId) {
        org.springframework.security.core.Authentication auth =
                org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Integer userId)) return false;
        return marks.existsByUserIdAndCafeId(userId, cafeId);
    }

    public long saveCount(Integer cafeId) {
        return marks.countByCafeId(cafeId);
    }
}
