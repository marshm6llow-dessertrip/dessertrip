package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import java.util.List;

public class PostListResponse {

    private List<PostSummary> posts;
    private int page;
    private int size;

    @JsonProperty("total_elements")
    private long totalElements;

    @JsonProperty("has_next")
    private boolean hasNext;

    public PostListResponse(List<PostSummary> posts, int page, int size, long totalElements, boolean hasNext) {
        this.posts = posts;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.hasNext = hasNext;
    }

    public List<PostSummary> getPosts() { return posts; }
    public int getPage() { return page; }
    public int getSize() { return size; }
    public long getTotalElements() { return totalElements; }
    public boolean isHasNext() { return hasNext; }

    public static class PostSummary {
        @JsonProperty("post_id")
        private Integer postId;

        @JsonProperty("post_category_id")
        private final Integer postCategoryId;

        @JsonProperty("post_title")
        private String postTitle;

        private AuthorInfo author;

        @JsonProperty("thumbnail_url")
        private String thumbnailUrl;

        @JsonProperty("like_count")
        private long likeCount;

        @JsonProperty("comment_count")
        private long commentCount;

        @JsonProperty("created_at")
        private LocalDateTime createdAt;


        public PostSummary(Integer postId,
                           Integer postCategoryId,
                           String postTitle,
                           AuthorInfo author,
                           String thumbnailUrl,
                           long likeCount,
                           long commentCount,
                           LocalDateTime createdAt) {
            this.postId = postId;
            this.postCategoryId = postCategoryId;
            this.postTitle = postTitle;
            this.author = author;
            this.thumbnailUrl = thumbnailUrl;
            this.likeCount = likeCount;
            this.commentCount = commentCount;
            this.createdAt = createdAt;
        }

        public Integer getPostId() { return postId; }
        public Integer getPostCategoryId() { return postCategoryId; }
        public String getPostTitle() { return postTitle; }
        public AuthorInfo getAuthor() { return author; }
        public String getThumbnailUrl() { return thumbnailUrl; }
        public long getLikeCount() { return likeCount; }
        public long getCommentCount() { return commentCount; }
        public LocalDateTime getCreatedAt() { return createdAt; }
    }

    public static class AuthorInfo {
        @JsonProperty("user_id")
        private Integer userId;

        @JsonProperty("user_name")
        private String userName;

        public AuthorInfo(Integer userId, String userName) {
            this.userId = userId;
            this.userName = userName;
        }

        public Integer getUserId() { return userId; }
        public String getUserName() { return userName; }
    }
}