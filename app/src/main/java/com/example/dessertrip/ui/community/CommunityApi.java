package com.example.dessertrip.ui.community;

import com.google.gson.annotations.SerializedName;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface CommunityApi {

    // ---- 게시글 ----
    @GET("api/v1/posts")
    Call<PostListResponse> getPosts(@Query("sort") String sort, @Query("page") int page, @Query("size") int size);

    @GET("api/v1/posts/{postId}")
    Call<PostDetailDto> getPostDetail(@Path("postId") int postId);

    @Multipart
    @POST("api/v1/posts")
    Call<PostDetailDto> createPost(@Part("request") RequestBody request, @Part List<MultipartBody.Part> photos);

    @Multipart
    @PATCH("api/v1/posts/{postId}")
    Call<PostDetailDto> updatePost(@Path("postId") int postId, @Part("request") RequestBody request, @Part List<MultipartBody.Part> photos);

    @DELETE("api/v1/posts/{postId}")
    Call<MessageResponse> deletePost(@Path("postId") int postId);

    // ---- 게시글 좋아요 / 북마크 ----
    @POST("api/v1/posts/{postId}/likes")
    Call<LikeResponse> likePost(@Path("postId") int postId);

    @DELETE("api/v1/posts/{postId}/likes")
    Call<LikeResponse> unlikePost(@Path("postId") int postId);

    @POST("api/v1/posts/{postId}/bookmarks")
    Call<BookmarkResponse> bookmarkPost(@Path("postId") int postId);

    @DELETE("api/v1/posts/{postId}/bookmarks")
    Call<BookmarkResponse> unbookmarkPost(@Path("postId") int postId);

    // ---- 댓글 / 답글 ----
    @GET("api/v1/posts/{postId}/comments")
    Call<CommentListResponse> getComments(@Path("postId") int postId, @Query("page") int page, @Query("size") int size);

    @POST("api/v1/posts/{postId}/comments")
    Call<CommentItemDto> createComment(@Path("postId") int postId, @Body CommentCreateDto request);

    @PATCH("api/v1/comments/{commentId}")
    Call<CommentItemDto> updateComment(@Path("commentId") int commentId, @Body CommentUpdateDto request);

    @DELETE("api/v1/comments/{commentId}")
    Call<MessageResponse> deleteComment(@Path("commentId") int commentId);

    @POST("api/v1/comments/{commentId}/likes")
    Call<CommentLikeResponse> likeComment(@Path("commentId") int commentId);

    @DELETE("api/v1/comments/{commentId}/likes")
    Call<CommentLikeResponse> unlikeComment(@Path("commentId") int commentId);

    // ---- 내 정보 조회 (본인 확인용) ----
    @GET("api/v1/users/me/profile")
    Call<MyProfileDto> getMyProfile();

    // ---- DTOs ----
    class PostListResponse {
        public List<PostSummaryDto> posts;
    }

    class PostSummaryDto {
        @SerializedName("post_id") public int postId;
        @SerializedName("post_category_id")
        public Integer postCategoryId;
        @SerializedName("post_title") public String postTitle;
        @SerializedName("post_text") public String postText;
        public AuthorDto author;
        @SerializedName("like_count") public int likeCount;
        @SerializedName("comment_count") public int commentCount;
        @SerializedName("created_at") public String createdAt;
    }

    class PostDetailDto {
        @SerializedName("post_id") public int postId;
        @SerializedName("post_title") public String postTitle;
        @SerializedName("post_text") public String postText;

        @SerializedName("cafe_name")
        public String cafeName;

        @SerializedName("dessert_name")
        public String dessertName;

        @SerializedName("dessert_category_name")
        public String dessertCategoryName;

        public CategoryDto category;
        public AuthorDto author;
        public Double rating;
        public List<String> images;
        @SerializedName("like_count") public int likeCount;
        @SerializedName("comment_count") public int commentCount;
        @SerializedName("is_liked") public boolean isLiked;
        @SerializedName("is_bookmarked") public boolean isBookmarked;
        @SerializedName("created_at") public String createdAt;
        @SerializedName("cafe_address")
        public String cafeAddress;

        @SerializedName("cafe_latitude")
        public Double cafeLatitude;

        @SerializedName("cafe_longitude")
        public Double cafeLongitude;
        @SerializedName("visit_date") public String visitDate;
    }

    class AuthorDto {
        @SerializedName("user_id") public int userId;
        @SerializedName("user_name") public String userName;
    }

    class CategoryDto {
        public int id;
        public String name;
    }

    class PostWriteRequest {
        @SerializedName("post_category_id") public int postCategoryId;
        @SerializedName("post_title") public String postTitle;
        @SerializedName("post_text") public String postText;

        public PostWriteRequest(String title, String text) {
            this(1, title, text);
        }

        public PostWriteRequest(int categoryId, String title, String text) {
            this.postCategoryId = categoryId;
            this.postTitle = title;
            this.postText = text;
        }
    }

    class LikeResponse {
        @SerializedName("post_id") public int postId;
        @SerializedName("is_liked") public boolean isLiked;
        @SerializedName("like_count") public int likeCount;
    }

    class BookmarkResponse {
        @SerializedName("post_id") public int postId;
        @SerializedName("is_bookmarked") public boolean isBookmarked;
    }

    class CommentListResponse {
        public List<CommentItemDto> comments;
    }

    class CommentItemDto {
        @SerializedName("comment_id") public int commentId;
        @SerializedName("parent_comment_id") public Integer parentCommentId;
        @SerializedName("user_id") public int userId;
        @SerializedName("user_name") public String userName;
        @SerializedName("comment_text") public String commentText;
        @SerializedName("like_count") public int likeCount;
        @SerializedName("is_liked") public boolean isLiked;
        @SerializedName("created_at") public String createdAt;
    }

    class CommentCreateDto {
        @SerializedName("comment_text") public String commentText;
        @SerializedName("parent_comment_id") public Integer parentCommentId;

        public CommentCreateDto(String commentText, Integer parentCommentId) {
            this.commentText = commentText;
            this.parentCommentId = parentCommentId;
        }
    }

    class CommentUpdateDto {
        @SerializedName("comment_text") public String commentText;

        public CommentUpdateDto(String commentText) {
            this.commentText = commentText;
        }
    }

    class CommentLikeResponse {
        @SerializedName("comment_id") public int commentId;
        @SerializedName("is_liked") public boolean isLiked;
        @SerializedName("like_count") public int likeCount;
    }
    class MessageResponse {
        public String message;
    }
    class MyProfileDto {
        @SerializedName("user_id") public Integer userId;
        @SerializedName("user_name") public String userName;
    }
}