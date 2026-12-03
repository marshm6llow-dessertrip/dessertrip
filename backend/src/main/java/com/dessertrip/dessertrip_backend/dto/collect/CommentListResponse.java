package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.List;

public record CommentListResponse(
        List<CommentItem> comments,
        int page,
        int size,
        @JsonProperty("total_elements") long totalElements,
        @JsonProperty("has_next") boolean hasNext
) {
    public record CommentItem(
            @JsonProperty("comment_id") Integer commentId,
            @JsonProperty("parent_comment_id") Integer parentCommentId,
            @JsonProperty("user_id") Integer userId,
            @JsonProperty("user_name") String userName,
            @JsonProperty("comment_text") String commentText,
            @JsonProperty("like_count") long likeCount,
            @JsonProperty("is_liked") boolean isLiked,
            @JsonProperty("created_at") LocalDateTime createdAt
    ) { }
}