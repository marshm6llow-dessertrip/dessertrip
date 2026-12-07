package com.dessertrip.dessertrip_backend.service.cafe;

import com.dessertrip.dessertrip_backend.common.collect.FileUrlResolver;
import com.dessertrip.dessertrip_backend.dto.cafe.CafeDetailResponse;
import com.dessertrip.dessertrip_backend.entity.collect.Cafe;
import com.dessertrip.dessertrip_backend.entity.collect.Dessert;
import com.dessertrip.dessertrip_backend.entity.collect.Post;
import com.dessertrip.dessertrip_backend.entity.collect.Sticker;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.repository.cafe.CafePostRepository;
import com.dessertrip.dessertrip_backend.repository.cafe.MapStickerRepository;
import com.dessertrip.dessertrip_backend.repository.collect.CafeRepository;
import com.dessertrip.dessertrip_backend.repository.collect.StickerRepository;
import com.dessertrip.dessertrip_backend.repository.collect.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 카페 상세 시트에 보여 줄 우리 데이터. (담당: 배시온)
 * 메뉴 = 이 카페에서 기록된 디저트(이름별), 기록 = 이 카페로 공유된 커뮤니티 게시글.
 * 기록 탭은 테이스팅 노트를 커뮤니티에 공유해 생긴 글만 보여 준다 (공유하지 않은 노트, 카페 없는 자유글은 제외).
 */
@Service
public class CafeDetailService {

    private static final int MAX_DESSERTS = 30;

    private final CafeRepository cafeRepository;
    private final MapStickerRepository dessertRepository;
    private final CafePostRepository postRepository;
    private final StickerRepository stickerRepository;
    private final UserRepository userRepository;
    private final FileUrlResolver urls;
    private final CafeBookmarkService bookmarks;

    public CafeDetailService(CafeRepository cafeRepository, MapStickerRepository dessertRepository,
                             CafePostRepository postRepository, StickerRepository stickerRepository,
                             UserRepository userRepository, FileUrlResolver urls, CafeBookmarkService bookmarks) {
        this.bookmarks = bookmarks;
        this.cafeRepository = cafeRepository;
        this.dessertRepository = dessertRepository;
        this.postRepository = postRepository;
        this.stickerRepository = stickerRepository;
        this.userRepository = userRepository;
        this.urls = urls;
    }

    @Transactional(readOnly = true)
    public CafeDetailResponse detail(String rawPlaceId) {
        if (rawPlaceId == null || rawPlaceId.isBlank()) return CafeDetailResponse.empty();
        Optional<Cafe> found = cafeRepository.findByGooglePlaceId(rawPlaceId.trim());
        if (found.isEmpty()) return CafeDetailResponse.empty();
        Cafe cafe = found.get();

        // ----- 메뉴: 디저트 이름별로 묶기 (최신 스티커, 기록 수, 별점 평균) -----
        List<Dessert> desserts = dessertRepository.findByCafeId(cafe.getId());
        Map<String, Group> groups = new LinkedHashMap<>();
        double ratingSum = 0;
        int ratingCount = 0;
        for (Dessert d : desserts) {
            String name = d.getName() == null ? "" : d.getName().trim();
            if (name.isEmpty()) continue;
            Group g = groups.computeIfAbsent(name, k -> new Group(d));   // 최신순이라 첫 항목이 최신 스티커
            g.count++;
            if (d.getRating() != null) {
                g.ratingSum += d.getRating();
                g.ratingCount++;
                ratingSum += d.getRating();
                ratingCount++;
            }
        }
        List<Group> sorted = new ArrayList<>(groups.values());
        sorted.sort(Comparator.comparingInt((Group g) -> g.count).reversed());   // 같은 수면 최신 순 유지
        List<CafeDetailResponse.DessertItem> items = new ArrayList<>();
        for (Group g : sorted) {
            if (items.size() >= MAX_DESSERTS) break;
            Dessert latest = g.latest;
            items.add(new CafeDetailResponse.DessertItem(latest.getName().trim(),
                    latest.getCategory() == null ? null : latest.getCategory().getName(),
                    urls.toUrl(latest.getSticker().getImgUrl()),
                    g.count,
                    g.ratingCount == 0 ? null : round1(g.ratingSum / g.ratingCount)));
        }

        // ----- 기록: 이 카페로 공유된 게시글 -----
        List<Post> posts = postRepository.findTop20ByCafeIdOrderByIdDesc(cafe.getId());
        Set<Integer> userIds = new HashSet<>();
        Set<Integer> stickerIds = new HashSet<>();
        Set<Integer> dessertIds = new HashSet<>();
        for (Post p : posts) {
            userIds.add(p.getUserId());
            if (p.getStickerId() != null) stickerIds.add(p.getStickerId());
            if (p.getDessertId() != null) dessertIds.add(p.getDessertId());
        }
        // 테이스팅 노트 공유 글의 제목은 "OO님이 테이스팅 노트를 작성했어요!" 라서 디저트 이름을 따로 보여 준다
        Map<Integer, String> dessertNames = new HashMap<>();
        for (Dessert d : dessertRepository.findAllById(dessertIds)) dessertNames.put(d.getId(), d.getName());
        Map<Integer, String> names = new HashMap<>();
        for (User u : userRepository.findAllById(userIds)) names.put(u.getId(), u.getName());
        Map<Integer, String> stickerUrls = new HashMap<>();
        for (Sticker s : stickerRepository.findAllById(stickerIds)) stickerUrls.put(s.getId(), urls.toUrl(s.getImgUrl()));
        List<CafeDetailResponse.RecordItem> records = new ArrayList<>();
        for (Post p : posts) {
            records.add(new CafeDetailResponse.RecordItem(p.getId(),
                    names.getOrDefault(p.getUserId(), "알 수 없음"),
                    p.getVisitDate() == null ? null : p.getVisitDate().toString(),
                    p.getDessertId() != null && dessertNames.get(p.getDessertId()) != null
                            ? dessertNames.get(p.getDessertId()) : p.getPostTitle(),
                    p.getPostText(), p.getRating(),
                    p.getStickerId() == null ? null : stickerUrls.get(p.getStickerId())));
        }

        return new CafeDetailResponse(cafe.getId(),
                ratingCount == 0 ? null : round1(ratingSum / ratingCount), ratingCount,
                desserts.size(), bookmarks.isMine(cafe.getId()), bookmarks.saveCount(cafe.getId()),
                items, records);
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static final class Group {
        final Dessert latest;
        int count;
        double ratingSum;
        int ratingCount;

        Group(Dessert latest) { this.latest = latest; }
    }
}
