package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CommentLikeResponse(
        @JsonProperty("comment_id") Integer commentId,
        @JsonProperty("is_liked") boolean isLiked,
        @JsonProperty("like_count") long likeCount
) { }