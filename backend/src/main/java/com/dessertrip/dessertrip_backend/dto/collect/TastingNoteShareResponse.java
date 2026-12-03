package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;

public record TastingNoteShareResponse(
        @JsonProperty("post_id") Integer postId,
        @JsonProperty("post_category_id") Integer postCategoryId,
        @JsonProperty("dessert_id") Integer dessertId,
        @JsonProperty("post_title") String postTitle,
        @JsonProperty("post_text") String postText,
        @JsonProperty("created_at") LocalDateTime createdAt,
        String message
) { }