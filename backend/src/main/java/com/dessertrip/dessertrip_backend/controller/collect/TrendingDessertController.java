package com.dessertrip.dessertrip_backend.controller.collect;

import com.dessertrip.dessertrip_backend.service.collect.TrendingDessertService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/desserts/trending")
public class TrendingDessertController {

    private final TrendingDessertService trendingDessertService;

    public TrendingDessertController(
            TrendingDessertService trendingDessertService
    ) {
        this.trendingDessertService = trendingDessertService;
    }

    @GetMapping
    public TrendingResponse getTrendingDesserts() {

        TrendingDessertService.TrendingResult result =
                trendingDessertService.getTrendingDesserts();

        List<TrendingItemResponse> items = result.items()
                .stream()
                .map(item -> new TrendingItemResponse(
                        item.rank(),
                        item.categoryId(),
                        item.categoryName(),
                        item.count()
                ))
                .toList();

        return new TrendingResponse(
                result.updatedAt(),
                items
        );
    }

    public record TrendingResponse(
            LocalDateTime updated_at,
            List<TrendingItemResponse> items
    ) {}

    public record TrendingItemResponse(
            int rank,
            Integer category_id,
            String category_name,
            Long count
    ) {}
}