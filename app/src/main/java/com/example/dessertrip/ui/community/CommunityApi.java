package com.example.dessertrip.ui.community;

import com.google.gson.annotations.SerializedName;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface CommunityApi {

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
    Call<Void> deletePost(@Path("postId") int postId);

    @POST("api/v1/posts/{postId}/like")
    Call<LikeResponse> togglePostLike(@Path("postId") int postId);

    @POST("api/v1/posts/{postId}/bookmark")
    Call<BookmarkResponse> toggleBookmark(@Path("postId") int postId);

    // ---- DTOs ----
    class PostListResponse {
        public List<PostSummaryDto> posts;
    }

    class PostSummaryDto {
        @SerializedName("post_id") public int postId;
        @SerializedName("post_category_id") public int postCategoryId;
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
        public CategoryDto category;
        public AuthorDto author;
        @SerializedName("like_count") public int likeCount;
        @SerializedName("comment_count") public int commentCount;
        @SerializedName("is_liked") public boolean isLiked;
        @SerializedName("is_bookmarked") public boolean isBookmarked;
        @SerializedName("created_at") public String createdAt;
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
        @SerializedName("post_category_id") public int postCategoryId = 1;
        @SerializedName("post_title") public String postTitle;
        @SerializedName("post_text") public String postText;

        public PostWriteRequest(String title, String text) {
            this.postTitle = title;
            this.postText = text;
        }
    }

    class LikeResponse {
        @SerializedName("is_liked") public boolean isLiked;
        @SerializedName("like_count") public int likeCount;
    }

    class BookmarkResponse {
        @SerializedName("is_bookmarked") public boolean isBookmarked;
    }
}