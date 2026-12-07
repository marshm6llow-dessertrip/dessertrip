package com.dessertrip.dessertrip_backend.dto.collect;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class PostDetailResponse {

    @JsonProperty("post_id")
    private Integer postId;

    @JsonProperty("post_title")
    private String postTitle;

    @JsonProperty("post_text")
    private String postText;

    private CategoryInfo category;
    private AuthorInfo author;

    @JsonProperty("cafe_id")
    private Integer cafeId;

    @JsonProperty("dessert_id")
    private Integer dessertId;

    @JsonProperty("cafe_menu_id")
    private Integer cafeMenuId;

    @JsonProperty("visit_date")
    private LocalDate visitDate;

    @JsonProperty("cafe_name")
    private String cafeName;

    @JsonProperty("dessert_name")
    private String dessertName;

    @JsonProperty("dessert_category_name")
    private String dessertCategoryName;

    @JsonProperty("cafe_address")
    private String cafeAddress;

    @JsonProperty("cafe_latitude")
    private Double cafeLatitude;

    @JsonProperty("cafe_longitude")
    private Double cafeLongitude;

    private Double rating;

    @JsonProperty("sticker_id")
    private Integer stickerId;

    private List<String> images;

    @JsonProperty("like_count")
    private long likeCount;

    @JsonProperty("comment_count")
    private long commentCount;

    @JsonProperty("is_liked")
    private boolean isLiked;

    @JsonProperty("is_bookmarked")
    private boolean isBookmarked;

    @JsonProperty("created_at")
    private LocalDateTime createdAt;

    public PostDetailResponse(Integer postId, String postTitle, String postText, CategoryInfo category,
                              AuthorInfo author, Integer cafeId, Integer dessertId, Integer cafeMenuId,
                              LocalDate visitDate, Double rating, Integer stickerId, List<String> images,
                              long likeCount, long commentCount, boolean isLiked, boolean isBookmarked,
                              LocalDateTime createdAt) {
        this.postId = postId;
        this.postTitle = postTitle;
        this.postText = postText;
        this.category = category;
        this.author = author;
        this.cafeId = cafeId;
        this.dessertId = dessertId;
        this.cafeMenuId = cafeMenuId;
        this.visitDate = visitDate;
        this.rating = rating;
        this.stickerId = stickerId;
        this.images = images;
        this.likeCount = likeCount;
        this.commentCount = commentCount;
        this.isLiked = isLiked;
        this.isBookmarked = isBookmarked;
        this.createdAt = createdAt;
    }

    public Integer getPostId() { return postId; }
    public String getPostTitle() { return postTitle; }
    public String getPostText() { return postText; }
    public CategoryInfo getCategory() { return category; }
    public AuthorInfo getAuthor() { return author; }
    public Integer getCafeId() { return cafeId; }
    public Integer getDessertId() { return dessertId; }
    public Integer getCafeMenuId() { return cafeMenuId; }
    public LocalDate getVisitDate() { return visitDate; }

    public String getCafeName() { return cafeName; }
    public String getDessertName() { return dessertName; }
    public String getCafeAddress() { return cafeAddress; }
    public Double getCafeLatitude() { return cafeLatitude; }
    public Double getCafeLongitude() { return cafeLongitude; }
    public String getDessertCategoryName() { return dessertCategoryName; }

    public void setTastingNoteInfo(String cafeName, String cafeAddress, Double cafeLatitude, Double cafeLongitude,
                                   String dessertName, String dessertCategoryName) {
        this.cafeName = cafeName;
        this.cafeAddress = cafeAddress;
        this.cafeLatitude = cafeLatitude;
        this.cafeLongitude = cafeLongitude;
        this.dessertName = dessertName;
        this.dessertCategoryName = dessertCategoryName;
    }
    public void setVisitDate(LocalDate visitDate) {
        this.visitDate = visitDate;
    }
    public Double getRating() { return rating; }
    public Integer getStickerId() { return stickerId; }
    public List<String> getImages() { return images; }
    public long getLikeCount() { return likeCount; }
    public long getCommentCount() { return commentCount; }
    public boolean getIsLiked() { return isLiked; }
    public boolean getIsBookmarked() { return isBookmarked; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public static class CategoryInfo {
        private Integer id;
        private String name;

        public CategoryInfo(Integer id, String name) {
            this.id = id;
            this.name = name;
        }

        public Integer getId() { return id; }
        public String getName() { return name; }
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