package com.example.dessertrip.ui.community;

import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;
import com.example.dessertrip.ui.collect.core.network.ApiErrorParser;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

public class PostRepository {

    private final CommunityApi api;
    private final ApiErrorParser parser;
    private final Gson gson;

    public PostRepository(CommunityApi api, ApiErrorParser parser, Gson gson) {
        this.api = api;
        this.parser = parser;
        this.gson = gson;
    }

    public String formatDate(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        if (raw.length() >= 10) {
            return raw.substring(0, 10).replace("-", ".");
        }
        return raw;
    }

    public void getAll(String sort, ApiCallback<List<Post>> callback) {
        parser.enqueue(api.getPosts(sort, 0, 50), new ApiCallback<CommunityApi.PostListResponse>() {
            @Override
            public void onSuccess(CommunityApi.PostListResponse data) {
                List<Post> result = new ArrayList<>();
                if (data != null && data.posts != null) {
                    for (CommunityApi.PostSummaryDto s : data.posts) {
                        String author = (s.author != null && s.author.userName != null) ? s.author.userName : "익명";
                        String text = s.postText != null ? s.postText : "";
                        result.add(new Post(
                                s.postId,
                                s.postCategoryId,
                                s.postTitle,
                                text,
                                author,
                                s.likeCount,
                                s.commentCount,
                                formatDate(s.createdAt)
                        ));
                    }
                }
                callback.onSuccess(result);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void getDetail(int postId, ApiCallback<Post> callback) {
        parser.enqueue(api.getPostDetail(postId), new ApiCallback<CommunityApi.PostDetailDto>() {
            @Override
            public void onSuccess(CommunityApi.PostDetailDto d) {
                if (d == null) {
                    callback.onSuccess(null);
                    return;
                }
                int catId = (d.category != null) ? d.category.id : 1;
                String author = (d.author != null && d.author.userName != null) ? d.author.userName : "익명";
                String text = d.postText != null ? d.postText : "";

                Post post = new Post(
                        d.postId,
                        catId,
                        d.postTitle,
                        text,
                        author,
                        d.likeCount,
                        d.commentCount,
                        formatDate(d.createdAt),
                        d.isLiked,
                        d.isBookmarked,
                        d.rating,
                        d.images
                );
                if (d.author != null) {
                    post.setAuthor_id(d.author.userId);
                }
                post.setCafe_name(d.cafeName);
                post.setDessert_name(d.dessertName);
                post.setDessert_category_name(d.dessertCategoryName);
                post.setCafe_address(d.cafeAddress);
                post.setCafe_latitude(d.cafeLatitude);
                post.setCafe_longitude(d.cafeLongitude);
                post.setVisit_date(d.visitDate);
                callback.onSuccess(post);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }
    public void getMyProfile(ApiCallback<CommunityApi.MyProfileDto> callback) {
        parser.enqueue(api.getMyProfile(), callback);
    }

    public void add(String title, String content, ApiCallback<Post> callback) {
        addWithPhotos(title, content, Collections.emptyList(), callback);
    }

    public void addWithPhotos(String title, String content, List<MultipartBody.Part> photos, ApiCallback<Post> callback) {
        RequestBody body = RequestBody.create(
                gson.toJson(new CommunityApi.PostWriteRequest(title, content)),
                MediaType.parse("application/json")
        );
        List<MultipartBody.Part> safePhotos = (photos != null) ? photos : Collections.emptyList();
        parser.enqueue(api.createPost(body, safePhotos), new ApiCallback<CommunityApi.PostDetailDto>() {
            @Override
            public void onSuccess(CommunityApi.PostDetailDto d) {
                callback.onSuccess(null);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void update(int postId, String title, String content, ApiCallback<Post> callback) {
        updateWithPhotos(postId, 1, title, content, Collections.emptyList(), callback);
    }

    public void updateWithPhotos(int postId, int categoryId, String title, String content, List<MultipartBody.Part> photos, ApiCallback<Post> callback) {
        RequestBody body = RequestBody.create(
                gson.toJson(new CommunityApi.PostWriteRequest(categoryId, title, content)),
                MediaType.parse("application/json")
        );
        List<MultipartBody.Part> safePhotos = (photos != null) ? photos : Collections.emptyList();
        parser.enqueue(api.updatePost(postId, body, safePhotos), new ApiCallback<CommunityApi.PostDetailDto>() {
            @Override
            public void onSuccess(CommunityApi.PostDetailDto d) {
                callback.onSuccess(null);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void delete(int postId, ApiCallback<Void> callback) {
        parser.enqueue(api.deletePost(postId), new ApiCallback<CommunityApi.MessageResponse>() {
            @Override
            public void onSuccess(CommunityApi.MessageResponse data) {
                callback.onSuccess(null);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void toggleLike(int postId, boolean currentlyLiked, ApiCallback<CommunityApi.LikeResponse> callback) {
        if (currentlyLiked) {
            parser.enqueue(api.unlikePost(postId), callback);
        } else {
            parser.enqueue(api.likePost(postId), callback);
        }
    }

    public void toggleBookmark(int postId, boolean currentlyBookmarked, ApiCallback<CommunityApi.BookmarkResponse> callback) {
        if (currentlyBookmarked) {
            parser.enqueue(api.unbookmarkPost(postId), callback);
        } else {
            parser.enqueue(api.bookmarkPost(postId), callback);
        }
    }

    public void getComments(int postId, ApiCallback<List<CommunityApi.CommentItemDto>> callback) {
        parser.enqueue(api.getComments(postId, 0, 100), new ApiCallback<CommunityApi.CommentListResponse>() {
            @Override
            public void onSuccess(CommunityApi.CommentListResponse data) {
                callback.onSuccess(data != null && data.comments != null ? data.comments : Collections.emptyList());
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void addComment(int postId, String text, Integer parentCommentId, ApiCallback<CommunityApi.CommentItemDto> callback) {
        parser.enqueue(api.createComment(postId, new CommunityApi.CommentCreateDto(text, parentCommentId)), callback);
    }

    public void updateComment(int commentId, String text, ApiCallback<CommunityApi.CommentItemDto> callback) {
        parser.enqueue(api.updateComment(commentId, new CommunityApi.CommentUpdateDto(text)), callback);
    }

    public void deleteComment(int commentId, ApiCallback<Void> callback) {
        parser.enqueue(api.deleteComment(commentId), new ApiCallback<CommunityApi.MessageResponse>() {
            @Override
            public void onSuccess(CommunityApi.MessageResponse data) {
                callback.onSuccess(null);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void toggleCommentLike(int commentId, boolean currentlyLiked, ApiCallback<CommunityApi.CommentLikeResponse> callback) {
        if (currentlyLiked) {
            parser.enqueue(api.unlikeComment(commentId), callback);
        } else {
            parser.enqueue(api.likeComment(commentId), callback);
        }
    }
}