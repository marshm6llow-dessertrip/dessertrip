package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;

public class CommentUpdateRequest {

    @JsonProperty("comment_text")
    private String commentText;

    public CommentUpdateRequest() {
    }

    public CommentUpdateRequest(String commentText) {
        this.commentText = commentText;
    }

    public String getCommentText() {
        return commentText;
    }

    public void setCommentText(String commentText) {
        this.commentText = commentText;
    }
}