package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PostLikeResponse(
        @JsonProperty("post_id") Integer postId,
        @JsonProperty("is_liked") boolean isLiked,
        @JsonProperty("like_count") long likeCount
) { }