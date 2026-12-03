package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommentResponse(
        @JsonProperty("comment_id") Integer commentId,
        @JsonProperty("post_id") Integer postId,
        @JsonProperty("parent_comment_id") Integer parentCommentId,
        @JsonProperty("user_id") Integer userId,
        @JsonProperty("user_name") String userName,
        @JsonProperty("comment_text") String commentText,
        @JsonProperty("like_count") long likeCount,
        @JsonProperty("is_liked") boolean isLiked,
        @JsonProperty("created_at") LocalDateTime createdAt
) { }