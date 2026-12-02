package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;

public class CommentCreateRequest {

    @JsonProperty("comment_text")
    private String commentText;

    @JsonProperty("parent_comment_id")
    private Integer parentCommentId;

    public CommentCreateRequest() { }

    public String getCommentText() { return commentText; }
    public Integer getParentCommentId() { return parentCommentId; }
}