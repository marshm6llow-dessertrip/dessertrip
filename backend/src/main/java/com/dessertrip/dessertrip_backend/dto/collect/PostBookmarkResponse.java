package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PostBookmarkResponse(
        @JsonProperty("post_id") Integer postId,
        @JsonProperty("is_bookmarked") boolean isBookmarked
) { }