package com.dessertrip.dessertrip_backend.service.collect;

import com.dessertrip.dessertrip_backend.repository.collect.PostRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class TrendingDessertService {

    private static final Logger log =
            LoggerFactory.getLogger(TrendingDessertService.class);

    private final PostRepository postRepository;

    private volatile TrendingResult cachedResult =
            new TrendingResult(null, List.of());

    public TrendingDessertService(PostRepository postRepository) {
        this.postRepository = postRepository;
    }

    // 서버 시작 직후 최초 집계
    @EventListener(ApplicationReadyEvent.class)
    public void initialize() {
        refresh();
    }

    // 매시간 정각 집계
    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Seoul")
    public synchronized void refresh() {
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = endTime.minusDays(7);

        try {
            List<PostRepository.TrendingCategoryRow> rows =
                    postRepository.findTrendingCategories(
                            startTime, endTime
                    );

            List<TrendingItem> items = new ArrayList<>();

            for (int i = 0; i < rows.size(); i++) {
                PostRepository.TrendingCategoryRow row = rows.get(i);

                items.add(new TrendingItem(
                        i + 1,
                        row.getCategoryId(),
                        row.getCategoryName(),
                        row.getUserCount()
                ));
            }

            cachedResult = new TrendingResult(
                    endTime,
                    List.copyOf(items)
            );

            log.info("Trending desserts refreshed: {} categories",
                    items.size());

        } catch (Exception e) {
            log.error("Failed to refresh trending desserts", e);
        }
    }

    public TrendingResult getTrendingDesserts() {
        return cachedResult;
    }

    public record TrendingItem(
            int rank,
            Integer categoryId,
            String categoryName,
            Long count
    ) {}

    public record TrendingResult(
            LocalDateTime updatedAt,
            List<TrendingItem> items
    ) {}
}